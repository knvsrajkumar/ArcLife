/**
 * Pure quota logic (no Firebase imports) so it can be unit-tested directly.
 */

export type Plan = "free" | "premium";
export type Kind = "chat" | "vision" | "theme" | "lookup";

/** Daily limits per plan. Premium limits are a fair-use cap. */
export const LIMITS: Record<Plan, Record<Kind, number>> = {
  free: { chat: 15, vision: 3, theme: 3, lookup: 10 },
  premium: { chat: 300, vision: 100, theme: 50, lookup: 150 },
};

/** Human-readable labels used in quota error messages. */
export const KIND_LABELS: Record<Kind, string> = {
  chat: "ARC chat messages",
  vision: "food scans",
  theme: "AI themes",
  lookup: "AI lookups",
};

/** Convert a Firestore Timestamp (duck-typed), Date or number (ms) to ms. */
function toMillis(v: unknown): number | null {
  if (v == null) return null;
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (v instanceof Date) return v.getTime();
  if (typeof v === "object" && typeof (v as { toMillis?: unknown }).toMillis === "function") {
    const ms = (v as { toMillis: () => number }).toMillis();
    return Number.isFinite(ms) ? ms : null;
  }
  return null;
}

/**
 * Premium if plan is "premium" / "premium_monthly" / "premium_yearly" and the expiry is missing or in the future.
 * An expiry value that cannot be parsed is treated as missing.
 */
export function effectivePlan(plan: unknown, planExpiry: unknown, nowMs: number): Plan {
  if (typeof plan !== "string" || !plan.toLowerCase().startsWith("premium")) return "free";
  const exp = toMillis(planExpiry);
  if (exp === null) return "premium";
  return exp > nowMs ? "premium" : "free";
}

/** Day key in Asia/Kolkata (UTC+05:30, no DST) as YYYY-MM-DD. */
export function dayKey(nowMs: number): string {
  const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000;
  return new Date(nowMs + IST_OFFSET_MS).toISOString().slice(0, 10);
}

export interface QuotaResult {
  allowed: boolean;
  limit: number;
  /** Remaining AFTER this request if allowed, else 0. */
  remaining: number;
}

/** `used` = count already consumed today (before this request). */
export function checkQuota(used: number, plan: Plan, kind: Kind): QuotaResult {
  const limit = LIMITS[plan][kind];
  const u = Number.isFinite(used) && used > 0 ? Math.floor(used) : 0;
  const allowed = u < limit;
  return { allowed, limit, remaining: allowed ? limit - u - 1 : 0 };
}
