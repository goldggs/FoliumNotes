/** Pure validation for bug report payloads. No I/O, so it is unit tested. */

export const MAX_BODY_BYTES = 32 * 1024;
export const MAX_TITLE = 100;
export const MAX_DESCRIPTION = 2000;
export const MAX_DIAGNOSTICS_BYTES = 8 * 1024;

export const CATEGORIES = [
  "Drawing",
  "PDF",
  "Folders",
  "Import or export",
  "Other",
  "Crash",
] as const;

export type Category = (typeof CATEGORIES)[number];

export interface BugReport {
  readonly title: string;
  readonly category: Category;
  readonly description: string;
  readonly diagnostics: Readonly<Record<string, unknown>>;
}

export type ValidationResult =
  | { readonly ok: true; readonly report: BugReport }
  | { readonly ok: false; readonly code: ValidationCode };

export type ValidationCode =
  | "body_too_large"
  | "not_json"
  | "not_object"
  | "title_missing"
  | "title_invalid"
  | "title_too_long"
  | "category_unknown"
  | "description_invalid"
  | "description_too_long"
  | "diagnostics_invalid"
  | "diagnostics_too_large";

const CONTROL_CHARS = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/;

export function validateReport(rawBody: string): ValidationResult {
  if (new TextEncoder().encode(rawBody).byteLength > MAX_BODY_BYTES) {
    return { ok: false, code: "body_too_large" };
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(rawBody);
  } catch {
    return { ok: false, code: "not_json" };
  }
  if (typeof parsed !== "object" || parsed === null || Array.isArray(parsed)) {
    return { ok: false, code: "not_object" };
  }
  const obj = parsed as Record<string, unknown>;

  const title = typeof obj.title === "string" ? obj.title.trim() : "";
  if (title.length === 0) return { ok: false, code: "title_missing" };
  if (title.length > MAX_TITLE) return { ok: false, code: "title_too_long" };
  if (CONTROL_CHARS.test(title)) return { ok: false, code: "title_invalid" };

  const category = obj.category;
  if (typeof category !== "string" || !(CATEGORIES as readonly string[]).includes(category)) {
    return { ok: false, code: "category_unknown" };
  }

  const description = obj.description === undefined ? "" : obj.description;
  if (typeof description !== "string") return { ok: false, code: "description_invalid" };
  if (description.length > MAX_DESCRIPTION) return { ok: false, code: "description_too_long" };

  const diagnostics = obj.diagnostics === undefined ? {} : obj.diagnostics;
  if (typeof diagnostics !== "object" || diagnostics === null || Array.isArray(diagnostics)) {
    return { ok: false, code: "diagnostics_invalid" };
  }
  const diagJson = JSON.stringify(diagnostics);
  if (new TextEncoder().encode(diagJson).byteLength > MAX_DIAGNOSTICS_BYTES) {
    return { ok: false, code: "diagnostics_too_large" };
  }

  return {
    ok: true,
    report: {
      title,
      category: category as Category,
      description,
      diagnostics: diagnostics as Record<string, unknown>,
    },
  };
}
