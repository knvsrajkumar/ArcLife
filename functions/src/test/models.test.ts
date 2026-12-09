import { test } from "node:test";
import assert from "node:assert/strict";
import { MODELS, modelCandidates, pickModel, pickModels } from "../models";

test("pickModel: default available -> default", () => {
  assert.equal(pickModel(MODELS.chat, new Set(MODELS.chat)), "llama-3.3-70b-versatile");
});

test("pickModel: default missing -> next", () => {
  const avail = new Set(["openai/gpt-oss-120b", "llama-3.1-8b-instant"]);
  assert.equal(pickModel(MODELS.chat, avail), "openai/gpt-oss-120b");
});

test("pickModel: all missing -> first", () => {
  assert.equal(pickModel(MODELS.chat, new Set(["something-else"])), MODELS.chat[0]);
});

test("pickModel: null or empty available -> first", () => {
  assert.equal(pickModel(MODELS.vision, null), MODELS.vision[0]);
  assert.equal(pickModel(MODELS.vision, new Set()), MODELS.vision[0]);
});

test("pickModels returns one per kind", () => {
  const m = pickModels(new Set(["groq/compound-mini", "meta-llama/llama-4-scout-17b-16e-instruct"]));
  assert.deepEqual(m, {
    chat: "llama-3.3-70b-versatile",
    vision: "meta-llama/llama-4-scout-17b-16e-instruct",
    search: "groq/compound-mini",
  });
});

test("modelCandidates puts picked model first, keeps the rest as fallbacks", () => {
  const c = modelCandidates("search", new Set(["groq/compound-mini"]));
  assert.deepEqual(c, ["groq/compound-mini", "groq/compound"]);
  assert.equal(modelCandidates("chat", null).length, MODELS.chat.length);
});
