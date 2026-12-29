import { CATEGORIES, validateReport, type BugReport } from "./validate.ts";

/*
 * FoliumNotes bug report relay.
 * Accepts POST to "/" only, validates the report, applies a per-client hourly limit,
 * and opens one GitHub issue. The app never sees the GitHub token.
 * Logs contain status codes and timestamps only. Report contents are never logged.
 */

export interface Env {
  readonly RATE_LIMIT: KVNamespace;
  readonly GITHUB_TOKEN: string;
  readonly CLIENT_SALT: string;
}

const REPO_OWNER = "ianthella";
const REPO_NAME = "FoliumNotes";
/** Maximum reports per client key per hour. Documented in relay/README.md. */
export const RATE_LIMIT_PER_HOUR = 5;
const HOUR_SECONDS = 3600;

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
  const bucketKey = `rl:${hourBucket(nowMs)}:${key}`;
  const current = Number((await kv.get(bucketKey)) ?? "0");
  if (current >= RATE_LIMIT_PER_HOUR) return false;
  await kv.put(bucketKey, String(current + 1), { expirationTtl: HOUR_SECONDS * 2 });
  return true;
}

function categoryLabel(category: string): string {
  return category.toLowerCase().replace(/ /g, "-");
}

/** Fixed issue template. Diagnostics are collapsed. */
export function renderIssueBody(report: BugReport): string {
  const diagnostics = JSON.stringify(report.diagnostics, null, 2);
  const description = report.description.length > 0 ? report.description : "(no description)";
  return [
    `**Category:** ${report.category}`,
    "",
    "### Description",
    "",
    description,
    "",
    "<details>",
    "<summary>Diagnostics</summary>",
    "",
    "```json",
    diagnostics,
    "```",
    "",
    "</details>",
    "",
    "_Submitted from the FoliumNotes app. Posted publicly on GitHub by the reporter._",
  ].join("\n");
}

async function createIssue(env: Env, report: BugReport): Promise<number | null> {
  const response = await fetch(
    `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/issues`,
    {
      method: "POST",
      headers: {
        authorization: `Bearer ${env.GITHUB_TOKEN}`,
        accept: "application/vnd.github+json",
        "x-github-api-version": "2022-11-28",
        "content-type": "application/json",
        "user-agent": "foliumnotes-relay",
      },
      body: JSON.stringify({
        title: `[${report.category}] ${report.title}`,
        body: renderIssueBody(report),
        labels: ["bug-report", "from-app", categoryLabel(report.category)],
      }),
    },
  );
  if (!response.ok) return null;
  const data = (await response.json()) as { number?: unknown };
  return typeof data.number === "number" ? data.number : null;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname !== "/") return fail(404, "not_found");
    if (request.method !== "POST") return fail(405, "method_not_allowed");

    const declared = Number(request.headers.get("content-length") ?? "0");
    if (declared > 32 * 1024) return fail(413, "body_too_large");

    const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
    const key = await clientKey(ip, env.CLIENT_SALT);
    if (!(await allowRequest(env.RATE_LIMIT, key, Date.now()))) {
      return fail(429, "rate_limited");
    }

    const raw = await request.text();
    const result = validateReport(raw);
    if (!result.ok) {
      const status = result.code === "body_too_large" ? 413 : 400;
      return fail(status, result.code);
    }
    if (!(CATEGORIES as readonly string[]).includes(result.report.category)) {
      return fail(400, "category_unknown");
    }

    try {
      const issueNumber = await createIssue(env, result.report);
      if (issueNumber === null) return fail(502, "upstream_failed");
      logStatus(201);
      return json(201, { ok: true, issueNumber });
    } catch {
      return fail(502, "upstream_failed");
    }
  },
} satisfies ExportedHandler<Env>;
