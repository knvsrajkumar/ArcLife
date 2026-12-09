import { test } from "node:test";
import assert from "node:assert/strict";
import { checkQuota, dayKey, effectivePlan, LIMITS } from "../quota";

test("free chat: allowed at used=14, blocked at 15", () => {
  const ok = checkQuota(14, "free", "chat");
  assert.equal(ok.allowed, true);
  assert.equal(ok.limit, 15);
  assert.equal(ok.remaining, 0);
  const blocked = checkQuota(15, "free", "chat");
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.remaining, 0);
  assert.equal(checkQuota(0, "free", "chat").remaining, 14);
});

test("free vision limit is 3", () => {
  assert.equal(checkQuota(2, "free", "vision").allowed, true);
  assert.equal(checkQuota(3, "free", "vision").allowed, false);
  assert.equal(checkQuota(3, "free", "vision").limit, 3);
});

test("free theme limit is 3", () => {
  assert.equal(checkQuota(2, "free", "theme").allowed, true);
  assert.equal(checkQuota(3, "free", "theme").allowed, false);
});

test("premium limits", () => {
  assert.deepEqual(LIMITS.premium, { chat: 300, vision: 100, theme: 50, lookup: 150 });
  assert.equal(checkQuota(15, "premium", "chat").allowed, true);
  assert.equal(checkQuota(10, "free", "lookup").allowed, false);
});

test("effectivePlan", () => {
  const now = Date.UTC(2026, 5, 1);
  assert.equal(effectivePlan("premium", now - 1000, now), "free", "expired premium -> free");
  assert.equal(effectivePlan("premium", now + 1000, now), "premium", "number ms in future");
  assert.equal(effectivePlan("premium", { toMillis: () => now + 86_400_000 }, now), "premium", "Timestamp-like");
  assert.equal(effectivePlan("premium", { toMillis: () => now - 1 }, now), "free", "expired Timestamp-like");
  assert.equal(effectivePlan("premium", undefined, now), "premium", "missing expiry");
  assert.equal(effectivePlan("premium", null, now), "premium", "null expiry");
  assert.equal(effectivePlan("free", now + 1000, now), "free");
  assert.equal(effectivePlan(undefined, undefined, now), "free");
});

test("dayKey uses IST (UTC+5:30)", () => {
  assert.equal(dayKey(Date.parse("2026-01-01T19:00:00Z")), "2026-01-02");
  assert.equal(dayKey(Date.parse("2026-01-01T18:29:59Z")), "2026-01-01");
  assert.equal(dayKey(Date.parse("2026-01-01T18:30:00Z")), "2026-01-02");
});
