import { test } from "node:test";
import assert from "node:assert/strict";
import { validateReport, MAX_BODY_BYTES } from "../src/validate.ts";

const good = { title: "Pen stops", category: "Drawing", description: "Happens on page 3", diagnostics: { app: "1.0.0" } };

test("accepts a valid report", () => {
  const result = validateReport(JSON.stringify(good));
  assert.equal(result.ok, true);
});

test("rejects bodies over 32 KB", () => {
  const big = JSON.stringify({ ...good, description: "a".repeat(MAX_BODY_BYTES) });
  assert.deepEqual(validateReport(big), { ok: false, code: "body_too_large" });
});

test("rejects non-JSON and non-object bodies", () => {
  assert.deepEqual(validateReport("{nope"), { ok: false, code: "not_json" });
  assert.deepEqual(validateReport("[1,2]"), { ok: false, code: "not_object" });
});

test("requires a title and caps it at 100 characters", () => {
  assert.deepEqual(validateReport(JSON.stringify({ ...good, title: "  " })), { ok: false, code: "title_missing" });
  assert.deepEqual(validateReport(JSON.stringify({ ...good, title: "x".repeat(101) })), { ok: false, code: "title_too_long" });
});

test("rejects control characters in the title", () => {
  assert.deepEqual(validateReport(JSON.stringify({ ...good, title: "a\u0007b" })), { ok: false, code: "title_invalid" });
});

test("rejects unknown categories", () => {
  assert.deepEqual(validateReport(JSON.stringify({ ...good, category: "Mind maps" })), { ok: false, code: "category_unknown" });
});

test("caps the description at 2000 characters", () => {
  assert.deepEqual(validateReport(JSON.stringify({ ...good, description: "x".repeat(2001) })), { ok: false, code: "description_too_long" });
});

test("rejects oversized diagnostics", () => {
  const diagnostics = { blob: "x".repeat(9 * 1024) };
  assert.deepEqual(validateReport(JSON.stringify({ ...good, diagnostics })), { ok: false, code: "diagnostics_too_large" });
});
