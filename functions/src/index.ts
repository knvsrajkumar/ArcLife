/**
 * ARC LIFE Cloud Functions: callable AI endpoints backed by Groq.
 *
 * Callables: aiChat, aiVision, aiTheme, aiLookup.
 * Each requires Firebase Auth and enforces a per-day quota stored at
 * users/{uid}/usage/{YYYY-MM-DD (IST)} with one numeric field per kind.
 *
 * Secret: GROQ_API_KEY in Google Cloud Secret Manager (create it in the console; see docs/DEPLOY.md).
 */
import * as admin from "firebase-admin";
import { setGlobalOptions } from "firebase-functions/v2";
import { onCall, HttpsError, CallableRequest, CallableOptions } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import * as logger from "firebase-functions/logger";

import { chatCompletion } from "./groq";
import { checkQuota, dayKey, effectivePlan, Kind, KIND_LABELS, Plan } from "./quota";
import {
  ARC_TOOLS,
  arcSystemPrompt,
  DEFAULT_LOOKUP_SYSTEM,
  DEFAULT_THEME_SYSTEM,
  FOOD_VISION_PROMPT,
  MAX_CONTEXT_CHARS,
} from "./prompts";

setGlobalOptions({ region: "asia-south1", maxInstances: 10 });

const GROQ_API_KEY = defineSecret("GROQ_API_KEY");

admin.initializeApp();
const db = admin.firestore();

const CALL_OPTS: CallableOptions = {
  secrets: [GROQ_API_KEY],
  enforceAppCheck: false,
  timeoutSeconds: 120,
  memory: "512MiB",
};

// ---------- Limits ----------
const MAX_MESSAGES = 24;
const MAX_MESSAGE_CHARS = 4000;
const MAX_TOOL_CALLS_JSON = 8000;
const MAX_IMAGES = 3;
const MAX_IMAGE_B64_CHARS = 1_572_864; // 1.5 MB of base64 text
const MAX_QUESTION_CHARS = 8000;
const MAX_THEME_PROMPT_CHARS = 2000;
const MAX_SYSTEM_CHARS = 8000;
const MAX_QUERY_CHARS = 2000;
const MAX_APP_NAME_CHARS = 30;

// ---------- Helpers ----------

function requireUid(request: CallableRequest<unknown>): string {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in to use ARC AI.");
  return uid;
}

function bad(message: string): never {
  throw new HttpsError("invalid-argument", message);
}

function asObject(data: unknown): Record<string, unknown> {
  if (!data || typeof data !== "object" || Array.isArray(data)) bad("Request must be an object.");
  return data as Record<string, unknown>;
}

/** Optional string with a max length; returns undefined when absent/empty. */
function optString(v: unknown, field: string, max: number): string | undefined {
  if (v === undefined || v === null || v === "") return undefined;
  if (typeof v !== "string") bad(`${field} must be a string.`);
  if (v.length > max) bad(`${field} is too long (max ${max} characters).`);
  return v;
}

function reqString(v: unknown, field: string, max: number): string {
  const s = optString(v, field, max);
  if (!s || !s.trim()) bad(`${field} is required.`);
  return s;
}

/** Remove <think>…</think> blocks some reasoning models emit. */
function stripThinking(text: string): string {
  return text.replace(/<think>[\s\S]*?<\/think>/gi, "").trim();
}

async function getPlan(uid: string, nowMs: number): Promise<Plan> {
  const snap = await db.doc(`users/${uid}`).get();
  const d = snap.data() ?? {};
  return effectivePlan(d.plan, d.planExpiry, nowMs);
}

interface Reservation {
  plan: Plan;
  remaining: number;
  /** Best-effort refund when the AI call fails. No-op if nothing was reserved. */
  refund: () => Promise<void>;
}

function quotaError(kind: Kind, plan: Plan, limit: number): HttpsError {
  const label = KIND_LABELS[kind];
  const message =
    plan === "free"
      ? `You've used today's ${limit} free ${label}. Upgrade to Premium for more, or try again tomorrow.`
      : `You've reached today's fair-use limit of ${limit} ${label}. Please try again tomorrow.`;
  return new HttpsError("resource-exhausted", message, { kind, limit, plan });
}

/**
 * Reserve one unit of `kind` for today in a transaction (before calling Groq).
 * When `count` is false, only reports remaining without consuming.
 */
async function reserveQuota(uid: string, kind: Kind, count = true): Promise<Reservation> {
  const nowMs = Date.now();
  const plan = await getPlan(uid, nowMs);
  const ref = db.doc(`users/${uid}/usage/${dayKey(nowMs)}`);

  if (!count) {
    const used = Number((await ref.get()).get(kind) ?? 0);
    const { limit } = checkQuota(used, plan, kind);
    return { plan, remaining: Math.max(0, limit - used), refund: async () => {} };
  }

  const result = await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const used = Number(snap.get(kind) ?? 0);
    const q = checkQuota(used, plan, kind);
    if (q.allowed) {
      tx.set(
        ref,
        { [kind]: used + 1, updatedAt: admin.firestore.FieldValue.serverTimestamp() },
        { merge: true },
      );
    }
    return q;
  });

  if (!result.allowed) throw quotaError(kind, plan, result.limit);

  return {
    plan,
    remaining: result.remaining,
    refund: async () => {
      try {
        await ref.update({ [kind]: admin.firestore.FieldValue.increment(-1) });
      } catch (e) {
        logger.warn("Quota refund failed", { uid, kind, error: String(e) });
      }
    },
  };
}

/** Run the AI call; refund the reserved quota if it throws. */
async function withQuota<T>(res: Reservation, fn: () => Promise<T>): Promise<T> {
  try {
    return await fn();
  } catch (e) {
    await res.refund();
    if (e instanceof HttpsError) throw e;
    logger.error("Unexpected AI error", { error: String(e) });
    throw new HttpsError("internal", "Something went wrong with ARC AI. Please try again.");
  }
}

function firstMessage(data: { choices?: Array<{ message?: unknown }> }) {
  const msg = data.choices?.[0]?.message as
    | { content?: string | null; tool_calls?: Array<{ id: string; function: { name: string; arguments: string } }> }
    | undefined;
  if (!msg) throw new HttpsError("unavailable", "ARC AI returned an empty answer. Please try again.");
  return msg;
}

// ---------- aiChat ----------

type ChatRole = "user" | "assistant" | "tool";

function validateMessages(raw: unknown): Array<Record<string, unknown>> {
  if (!Array.isArray(raw) || raw.length === 0) bad("messages must be a non-empty array.");
  if (raw.length > MAX_MESSAGES) bad(`Too many messages (max ${MAX_MESSAGES}).`);

  return raw.map((m, i) => {
    if (!m || typeof m !== "object") bad(`messages[${i}] must be an object.`);
    const o = m as Record<string, unknown>;
    const role = o.role as ChatRole;
    if (role !== "user" && role !== "assistant" && role !== "tool") {
      bad(`messages[${i}].role must be "user", "assistant" or "tool".`);
    }
    const content = o.content;
    if (content !== null && content !== undefined && typeof content !== "string") {
      bad(`messages[${i}].content must be a string or null.`);
    }
    if (typeof content === "string" && content.length > MAX_MESSAGE_CHARS) {
      bad(`messages[${i}].content is too long (max ${MAX_MESSAGE_CHARS} characters).`);
    }

    const out: Record<string, unknown> = { role, content: content ?? (role === "assistant" ? null : "") };

    if (role === "tool") {
      if (typeof o.tool_call_id !== "string" || !o.tool_call_id) bad(`messages[${i}].tool_call_id is required for tool messages.`);
      out.tool_call_id = o.tool_call_id;
      if (typeof o.name === "string") out.name = o.name.slice(0, 64);
    }
    if (role === "assistant" && o.tool_calls !== undefined && o.tool_calls !== null) {
      if (!Array.isArray(o.tool_calls)) bad(`messages[${i}].tool_calls must be an array.`);
      if (JSON.stringify(o.tool_calls).length > MAX_TOOL_CALLS_JSON) bad(`messages[${i}].tool_calls is too large.`);
      if (o.tool_calls.length > 0) out.tool_calls = o.tool_calls;
    }
    if (role === "user" && !(typeof content === "string" && content.trim())) {
      bad(`messages[${i}].content is required for user messages.`);
    }
    return out;
  });
}

export const aiChat = onCall(CALL_OPTS, async (request) => {
  const uid = requireUid(request);
  const data = asObject(request.data);
  const messages = validateMessages(data.messages);
  const context = optString(data.context, "context", MAX_CONTEXT_CHARS);
  const appName = optString(data.appName, "appName", MAX_APP_NAME_CHARS);
  if (data.tools !== undefined && typeof data.tools !== "boolean") bad("tools must be a boolean.");
  const useTools = data.tools !== false;

  // Only new user turns count; tool-result follow-ups are free.
  const counts = messages[messages.length - 1].role === "user";
  const res = await reserveQuota(uid, "chat", counts);

  return withQuota(res, async () => {
    const body: Record<string, unknown> = {
      messages: [{ role: "system", content: arcSystemPrompt(appName, context) }, ...messages],
      temperature: 0.6,
      max_completion_tokens: 700,
    };
    if (useTools) {
      body.tools = ARC_TOOLS;
      body.tool_choice = "auto";
    }
    const { data: out, model } = await chatCompletion(GROQ_API_KEY.value(), "chat", body);
    const msg = firstMessage(out);
    return {
      content: stripThinking(msg.content ?? ""),
      toolCalls: (msg.tool_calls ?? []).map((t) => ({
        id: t.id,
        name: t.function?.name,
        arguments: t.function?.arguments ?? "{}",
      })),
      model,
      remaining: res.remaining,
    };
  });
});

// ---------- aiVision ----------

function validateImages(raw: unknown): string[] {
  if (!Array.isArray(raw) || raw.length < 1 || raw.length > MAX_IMAGES) {
    bad(`images must contain 1 to ${MAX_IMAGES} photos.`);
  }
  return raw.map((img, i) => {
    if (typeof img !== "string" || !img) bad(`images[${i}] must be a base64 JPEG string.`);
    // Be lenient if a data: prefix slipped through.
    const b64 = img.replace(/^data:[^,]*,/, "").replace(/\s+/g, "");
    if (b64.length > MAX_IMAGE_B64_CHARS) bad(`images[${i}] is too large (max 1.5 MB). Please use a smaller photo.`);
    if (!/^[A-Za-z0-9+/]+={0,2}$/.test(b64)) bad(`images[${i}] is not valid base64.`);
    return b64;
  });
}

export const aiVision = onCall(CALL_OPTS, async (request) => {
  const uid = requireUid(request);
  const data = asObject(request.data);
  const images = validateImages(data.images);
  const mode = data.mode ?? "food";
  if (mode !== "food" && mode !== "ask") bad('mode must be "food" or "ask".');
  const question = optString(data.question, "question", MAX_QUESTION_CHARS);
  if (mode === "ask" && !question?.trim()) bad("question is required in ask mode.");

  const res = await reserveQuota(uid, "vision");

  return withQuota(res, async () => {
    const text = mode === "food" ? (question ? `${FOOD_VISION_PROMPT}\n\nUser note: ${question}` : FOOD_VISION_PROMPT) : question!;
    const content = [
      { type: "text", text },
      ...images.map((b64) => ({ type: "image_url", image_url: { url: `data:image/jpeg;base64,${b64}` } })),
    ];
    const body: Record<string, unknown> = {
      messages: [{ role: "user", content }],
      temperature: mode === "food" ? 0.2 : 0.5,
      max_completion_tokens: 1024,
    };
    if (mode === "food") body.response_format = { type: "json_object" };

    const { data: out, model } = await chatCompletion(GROQ_API_KEY.value(), "vision", body);
    return { content: stripThinking(firstMessage(out).content ?? ""), model, remaining: res.remaining };
  });
});

// ---------- aiTheme ----------

export const aiTheme = onCall(CALL_OPTS, async (request) => {
  const uid = requireUid(request);
  const data = asObject(request.data);
  const prompt = reqString(data.prompt, "prompt", MAX_THEME_PROMPT_CHARS);
  const system = optString(data.system, "system", MAX_SYSTEM_CHARS) ?? DEFAULT_THEME_SYSTEM;

  const res = await reserveQuota(uid, "theme");

  return withQuota(res, async () => {
    const { data: out, model } = await chatCompletion(GROQ_API_KEY.value(), "chat", {
      messages: [
        { role: "system", content: system },
        { role: "user", content: prompt },
      ],
      response_format: { type: "json_object" },
      temperature: 0.7,
      max_completion_tokens: 900,
    });
    return { content: stripThinking(firstMessage(out).content ?? ""), model, remaining: res.remaining };
  });
});

// ---------- aiLookup ----------

export const aiLookup = onCall(CALL_OPTS, async (request) => {
  const uid = requireUid(request);
  const data = asObject(request.data);
  const query = reqString(data.query, "query", MAX_QUERY_CHARS);
  const kind = data.kind;
  if (kind !== "food" && kind !== "exercise" && kind !== "theme") bad('kind must be "food", "exercise" or "theme".');
  const system = optString(data.system, "system", MAX_SYSTEM_CHARS) ?? DEFAULT_LOOKUP_SYSTEM[kind];

  const res = await reserveQuota(uid, kind === "theme" ? "theme" : "lookup");

  return withQuota(res, async () => {
    // Compound (search) models don't support tools/response_format: JSON is requested in the prompt.
    const { data: out, model } = await chatCompletion(GROQ_API_KEY.value(), "search", {
      messages: [
        { role: "system", content: system },
        { role: "user", content: `${query}\n\nRespond with ONLY the JSON object.` },
      ],
      temperature: 0.3,
      max_completion_tokens: 1024,
    });
    return { content: stripThinking(firstMessage(out).content ?? ""), model, remaining: res.remaining };
  });
});
