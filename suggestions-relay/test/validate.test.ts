import { test } from "node:test";
import assert from "node:assert/strict";
import { MAX_DESCRIPTION, MAX_TITLE, validateSuggestion } from "../src/validate.ts";

/* Pure validation: no I/O. */

const valid = {
  title: "Grid snapping",
  category: "Missing feature",
  description: "Snap strokes to a grid",
  diagnostics: { appVersion: "1.0.0 (29)" },
};

function withField(field: string, value: unknown): string {
  return JSON.stringify({ ...valid, [field]: value });
}

test("accepts a valid suggestion and trims its text", () => {
  const result = validateSuggestion(withField("title", "  Grid snapping  "));
  assert.equal(result.ok, true);
  if (result.ok) assert.equal(result.suggestion.title, "Grid snapping");
});

test("rejects bodies over 32 KB", () => {
  const big = JSON.stringify({ ...valid, description: "x".repeat(33 * 1024) });
  assert.deepEqual(validateSuggestion(big), { ok: false, code: "body_too_large" });
});

test("rejects non-JSON and non-object bodies", () => {
  assert.deepEqual(validateSuggestion("{nope"), { ok: false, code: "not_json" });
  assert.deepEqual(validateSuggestion("[]"), { ok: false, code: "not_object" });
  assert.deepEqual(validateSuggestion("\"text\""), { ok: false, code: "not_object" });
});

test("requires a title and caps it at 100 characters", () => {
  assert.deepEqual(validateSuggestion(withField("title", "   ")), { ok: false, code: "title_missing" });
  assert.deepEqual(validateSuggestion(withField("title", undefined)), { ok: false, code: "title_missing" });
  assert.deepEqual(validateSuggestion(withField("title", "x".repeat(MAX_TITLE + 1))), {
    ok: false,
    code: "title_too_long",
  });
  assert.equal(validateSuggestion(withField("title", "x".repeat(MAX_TITLE))).ok, true);
});

test("rejects control characters in the title", () => {
  assert.deepEqual(validateSuggestion(withField("title", "bad\u0007title")), { ok: false, code: "title_invalid" });
});

test("accepts only the three suggestion categories", () => {
  for (const category of ["Missing feature", "Tune something", "Other"]) {
    assert.equal(validateSuggestion(withField("category", category)).ok, true, category);
  }
  // Bug report categories are not valid for suggestions.
  for (const category of ["Drawing", "Crash", "missing feature", "", undefined]) {
    assert.deepEqual(validateSuggestion(withField("category", category)), { ok: false, code: "category_unknown" });
  }
});

test("requires a description, trimmed and non-empty, capped at 2000 characters", () => {
  assert.deepEqual(validateSuggestion(withField("description", undefined)), {
    ok: false,
    code: "description_missing",
  });
  assert.deepEqual(validateSuggestion(withField("description", "  ")), { ok: false, code: "description_missing" });
  assert.deepEqual(validateSuggestion(withField("description", 5)), { ok: false, code: "description_missing" });
  assert.deepEqual(validateSuggestion(withField("description", "x".repeat(MAX_DESCRIPTION + 1))), {
    ok: false,
    code: "description_too_long",
  });
  assert.equal(validateSuggestion(withField("description", "x".repeat(MAX_DESCRIPTION))).ok, true);
});

test("rejects oversized or non-object diagnostics", () => {
  assert.deepEqual(validateSuggestion(withField("diagnostics", [])), { ok: false, code: "diagnostics_invalid" });
  const big = withField("diagnostics", { blob: "x".repeat(9 * 1024) });
  assert.deepEqual(validateSuggestion(big), { ok: false, code: "diagnostics_too_large" });
});
