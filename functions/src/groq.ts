/**
 * Minimal Groq (OpenAI-compatible) client using Node's global fetch.
 * - Lists available models once per cold start (cached promise).
 * - Falls back to the next model of the same kind when a model is missing
 *   or decommissioned.
 * - Maps upstream errors to callable HttpsErrors.
 */
import { HttpsError } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import { ModelKind, modelCandidates } from "./models";

const BASE_URL = "https://api.groq.com/openai/v1";
const TIMEOUT_MS = 60_000;
const MODELS_TIMEOUT_MS = 10_000;

/** Cached per instance. null result = could not fetch (we retry next time). */
let modelsPromise: Promise<Set<string> | null> | null = null;

async function fetchWithTimeout(url: string, init: RequestInit, ms: number): Promise<Response> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), ms);
  try {
    return await fetch(url, { ...init, signal: ctrl.signal });
  } finally {
    clearTimeout(timer);
  }
}

/** Set of model ids available to this key, or null if the list couldn't be fetched. */
export function getAvailableModels(key: string): Promise<Set<string> | null> {
  if (!modelsPromise) {
    modelsPromise = (async () => {
      try {
        const res = await fetchWithTimeout(
          `${BASE_URL}/models`,
          { headers: { Authorization: `Bearer ${key}` } },
          MODELS_TIMEOUT_MS,
        );
        if (!res.ok) {
          logger.warn(`Groq /models returned HTTP ${res.status}; using default models.`);
          return null;
        }
        const json = (await res.json()) as { data?: Array<{ id?: string }> };
        const ids = new Set((json.data ?? []).map((m) => m.id).filter((id): id is string => !!id));
        return ids.size > 0 ? ids : null;
      } catch (e) {
        logger.warn("Could not fetch Groq model list; using default models.", { error: String(e) });
        return null;
      }
    })().then((set) => {
      if (set === null) modelsPromise = null; // allow a retry on the next request
      return set;
    });
  }
  return modelsPromise;
}

/** OpenAI-style chat completion response (only the fields we use). */
export interface ChatCompletionResponse {
  choices?: Array<{
    message?: {
      role?: string;
      content?: string | null;
      tool_calls?: Array<{ id: string; type?: string; function: { name: string; arguments: string } }>;
    };
    finish_reason?: string;
  }>;
  [k: string]: unknown;
}

export interface ChatResult {
  data: ChatCompletionResponse;
  model: string;
}

/** True when the error means "this model can't be used, try another". */
function isModelUnavailable(status: number, errText: string): boolean {
  return (
    status === 404 ||
    errText.includes("model_not_found") ||
    errText.includes("model_decommissioned")
  );
}

function mapHttpError(status: number): HttpsError {
  if (status === 429) {
    return new HttpsError("resource-exhausted", "ARC AI is busy right now. Try again in a minute.");
  }
  if (status === 401 || status === 403) {
    return new HttpsError("internal", "AI service is misconfigured.");
  }
  if (status >= 500) {
    return new HttpsError("unavailable", "ARC AI is temporarily unavailable. Please try again.");
  }
  return new HttpsError("internal", "ARC AI could not process this request.");
}

/**
 * POST /chat/completions. `body` must not include `model`; the model is chosen
 * from the given kind's list, falling back to the next one if unavailable.
 */
export async function chatCompletion(
  key: string,
  kind: ModelKind,
  body: Record<string, unknown>,
): Promise<ChatResult> {
  const available = await getAvailableModels(key);
  const candidates = modelCandidates(kind, available);

  for (let i = 0; i < candidates.length; i++) {
    const model = candidates[i];
    let res: Response;
    try {
      res = await fetchWithTimeout(
        `${BASE_URL}/chat/completions`,
        {
          method: "POST",
          headers: { Authorization: `Bearer ${key}`, "Content-Type": "application/json" },
          body: JSON.stringify({ ...body, model }),
        },
        TIMEOUT_MS,
      );
    } catch (e) {
      const timedOut = (e as { name?: string })?.name === "AbortError";
      logger.error(`Groq request ${timedOut ? "timed out" : "failed"}`, { model, error: String(e) });
      throw new HttpsError(
        "unavailable",
        timedOut ? "ARC AI took too long to answer. Please try again." : "Could not reach ARC AI. Please try again.",
      );
    }

    if (res.ok) {
      const data = (await res.json()) as ChatCompletionResponse;
      logger.log(`Groq ${kind} model used: ${model}`, { kind, model, attempt: i + 1 });
      return { data, model };
    }

    const errText = await res.text().catch(() => "");
    if (isModelUnavailable(res.status, errText) && i < candidates.length - 1) {
      logger.warn(`Groq model unavailable, falling back`, { model, status: res.status, next: candidates[i + 1] });
      continue;
    }
    logger.error("Groq error", { model, status: res.status, body: errText.slice(0, 500) });
    throw mapHttpError(res.status);
  }
  // Unreachable: the loop either returns or throws on the last candidate.
  throw new HttpsError("unavailable", "No ARC AI model is available right now.");
}
