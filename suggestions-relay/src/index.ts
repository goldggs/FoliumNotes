import { CATEGORIES, validateSuggestion, type Suggestion } from "./validate.ts";

/*
 * FoliumNotes suggestion relay.
 * Accepts POST to "/" only, validates the suggestion, applies a per-client hourly limit,
 * and opens one GitHub Discussion in the Ideas category. The app never sees the GitHub token.
 * Logs contain status codes and timestamps only. Suggestion contents are never logged.
 */

export interface Env {
  readonly RATE_LIMIT: KVNamespace;
  readonly GITHUB_TOKEN: string;
  readonly CLIENT_SALT: string;
  readonly REPO_NODE_ID: string;
  readonly IDEAS_CATEGORY_ID: string;
}

/** Maximum suggestions per client key per hour. Documented in suggestions-relay/README.md. */
export const RATE_LIMIT_PER_HOUR = 5;
const HOUR_SECONDS = 3600;
const PLACEHOLDER_PREFIX = "REPLACE_";

const CREATE_DISCUSSION = `
mutation CreateSuggestion($repo: ID!, $category: ID!, $title: String!, $body: String!) {
  createDiscussion(input: { repositoryId: $repo, categoryId: $category, title: $title, body: $body }) {
    discussion { number }
  }
}`;

type JsonBody = Record<string, unknown>;

function json(status: number, body: JsonBody): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
    },
  });
}

function logStatus(status: number): void {
  console.log(JSON.stringify({ ts: new Date().toISOString(), status }));
}

function fail(status: number, error: string): Response {
  logStatus(status);
  return json(status, { ok: false, error });
}

/** Hashes the caller address with a secret salt so raw IPs are never stored. */
export async function clientKey(ip: string, salt: string): Promise<string> {
  const data = new TextEncoder().encode(`${salt}:${ip}`);
  const digest = await crypto.subtle.digest("SHA-256", data);
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function hourBucket(nowMs: number): number {
  return Math.floor(nowMs / 1000 / HOUR_SECONDS);
}

/**
 * Counts this request against the hourly limit.
 * Returns false when the limit is already reached. KV is eventually consistent,
 * so this is a brake against abuse, not an exact counter.
 */
export async function allowRequest(kv: KVNamespace, key: string, nowMs: number): Promise<boolean> {
  const bucketKey = `srl:${hourBucket(nowMs)}:${key}`;
  const current = Number((await kv.get(bucketKey)) ?? "0");
  if (current >= RATE_LIMIT_PER_HOUR) return false;
  await kv.put(bucketKey, String(current + 1), { expirationTtl: HOUR_SECONDS * 2 });
  return true;
}

/** The Worker posts only when both public IDs have been replaced by the owner. */
export function isConfigured(env: Env): boolean {
  return [env.REPO_NODE_ID, env.IDEAS_CATEGORY_ID].every(
    (value) => value.length > 0 && !value.startsWith(PLACEHOLDER_PREFIX),
  );
}

/** A code fence longer than any backtick run inside [text], so user text cannot close it early. */
function fenceFor(text: string): string {
  const longest = Math.max(0, ...(text.match(/`+/g) ?? []).map((run) => run.length));
  return "`".repeat(Math.max(3, longest + 1));
}

/** Fixed discussion template. Diagnostics are collapsed. */
export function renderDiscussionBody(suggestion: Suggestion): string {
  const diagnostics = JSON.stringify(suggestion.diagnostics, null, 2);
  const fence = fenceFor(diagnostics);
  return [
    `**Category:** ${suggestion.category}`,
    "",
    "### What the user would like to change or add",
    "",
    suggestion.description,
    "",
    "<details>",
    "<summary>Diagnostics</summary>",
    "",
    `${fence}json`,
    diagnostics,
    fence,
    "",
    "</details>",
    "",
    "_Submitted from the FoliumNotes app. Posted publicly on GitHub by the sender._",
  ].join("\n");
}

/** Creates one discussion and returns its number, or null when GitHub did not confirm it. */
async function createDiscussion(env: Env, suggestion: Suggestion): Promise<number | null> {
  const response = await fetch("https://api.github.com/graphql", {
    method: "POST",
    headers: {
      authorization: `Bearer ${env.GITHUB_TOKEN}`,
      accept: "application/json",
      "content-type": "application/json",
      "user-agent": "foliumnotes-suggestions-relay",
    },
    body: JSON.stringify({
      query: CREATE_DISCUSSION,
      variables: {
        repo: env.REPO_NODE_ID,
        category: env.IDEAS_CATEGORY_ID,
        title: suggestion.title,
        body: renderDiscussionBody(suggestion),
      },
    }),
  });
  if (!response.ok) return null;
  const data = (await response.json()) as {
    errors?: unknown;
    data?: { createDiscussion?: { discussion?: { number?: unknown } | null } | null } | null;
  };
  if (data.errors !== undefined) return null;
  const number = data.data?.createDiscussion?.discussion?.number;
  return typeof number === "number" ? number : null;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname !== "/") return fail(404, "not_found");
    if (request.method !== "POST") return fail(405, "method_not_allowed");

    const declared = Number(request.headers.get("content-length") ?? "0");
    if (declared > 32 * 1024) return fail(413, "body_too_large");

    if (!isConfigured(env)) return fail(503, "not_configured");

    const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
    const key = await clientKey(ip, env.CLIENT_SALT);
    if (!(await allowRequest(env.RATE_LIMIT, key, Date.now()))) {
      return fail(429, "rate_limited");
    }

    const raw = await request.text();
    const result = validateSuggestion(raw);
    if (!result.ok) {
      const status = result.code === "body_too_large" ? 413 : 400;
      return fail(status, result.code);
    }
    if (!(CATEGORIES as readonly string[]).includes(result.suggestion.category)) {
      return fail(400, "category_unknown");
    }

    try {
      const discussionNumber = await createDiscussion(env, result.suggestion);
      if (discussionNumber === null) return fail(502, "upstream_failed");
      logStatus(201);
      return json(201, { ok: true, discussionNumber });
    } catch {
      return fail(502, "upstream_failed");
    }
  },
} satisfies ExportedHandler<Env>;
