/**
 * ============================================================================
 *  THE single editable model config for ARC AI.
 *  Edit these lists to change which Groq models are used. The first entry of
 *  each list is the default; later entries are fallbacks used when a model is
 *  not listed by Groq's /models endpoint or is decommissioned at call time.
 * ============================================================================
 */

export type ModelKind = "chat" | "vision" | "search";

export const MODELS: Record<ModelKind, string[]> = {
  chat: [
    "llama-3.3-70b-versatile",
    "openai/gpt-oss-120b",
    "openai/gpt-oss-20b",
    "llama-3.1-8b-instant",
    "qwen/qwen3-32b",
    "moonshotai/kimi-k2-instruct",
  ],
  vision: [
    "meta-llama/llama-4-maverick-17b-128e-instruct",
    "meta-llama/llama-4-scout-17b-16e-instruct",
  ],
  // Compound models have built-in web search. They do NOT support tools or response_format.
  search: ["groq/compound", "groq/compound-mini"],
};

/**
 * Pick the first model in `list` that is available.
 * If availability is unknown (null/empty) or nothing matches, returns list[0].
 */
export function pickModel(list: string[], available: Set<string> | null): string {
  if (!available || available.size === 0) return list[0];
  return list.find((m) => available.has(m)) ?? list[0];
}

/** Pick a model for every kind. */
export function pickModels(available: Set<string> | null): Record<ModelKind, string> {
  return {
    chat: pickModel(MODELS.chat, available),
    vision: pickModel(MODELS.vision, available),
    search: pickModel(MODELS.search, available),
  };
}

/**
 * Ordered list of models to try for a kind: the picked one first, then the
 * remaining models of the list (in order). Used for runtime fallback.
 */
export function modelCandidates(kind: ModelKind, available: Set<string> | null): string[] {
  const list = MODELS[kind];
  const first = pickModel(list, available);
  return [first, ...list.filter((m) => m !== first)];
}
