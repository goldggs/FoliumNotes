import { test } from "node:test";
import assert from "node:assert/strict";
import worker, { RATE_LIMIT_PER_HOUR, allowRequest, clientKey, renderIssueBody } from "../src/index.ts";

/* Mocks only: no live KV, no live GitHub. The token below is a fake value that must never appear in a response. */

const FAKE_TOKEN = "ghp_fake_token_for_tests_only";

function memoryKv() {
  const store = new Map<string, string>();
  return {
    store,
    get: async (key: string) => store.get(key) ?? null,
    put: async (key: string, value: string) => {
      store.set(key, value);
    },
  };
}

function env(kv = memoryKv()) {
  return { RATE_LIMIT: kv, GITHUB_TOKEN: FAKE_TOKEN, CLIENT_SALT: "test-salt" };
}

const validBody = JSON.stringify({
  title: "Pen stops",
  category: "Drawing",
  description: "Happens on page 3",
  diagnostics: { appVersion: "1.0.0" },
});

function post(body: string, ip = "203.0.113.7"): Request {
  return new Request("https://relay.example.test/", {
    method: "POST",
    headers: { "content-type": "application/json", "cf-connecting-ip": ip },
    body,
  });
}

async function withFetch<T>(
  handler: (url: string, init: RequestInit) => Response,
  run: () => Promise<T>,
): Promise<T> {
  const original = globalThis.fetch;
  globalThis.fetch = (async (input: unknown, init?: RequestInit) =>
    handler(String(input), init ?? {})) as unknown as typeof fetch;
  try {
    return await run();
  } finally {
    globalThis.fetch = original;
  }
}

test("only POST to the root path is accepted", async () => {
  const get = await worker.fetch(new Request("https://relay.example.test/", { method: "GET" }), env());
  assert.equal(get.status, 405);
  const other = await worker.fetch(new Request("https://relay.example.test/x", {
    method: "POST",
    body: validBody,
  }), env());
  assert.equal(other.status, 404);
});

test("a valid report opens one issue with labels and returns its number", async () => {
  const calls: { url: string; init: RequestInit }[] = [];
  const response = await withFetch(
    (url, init) => {
      calls.push({ url, init });
      return new Response(JSON.stringify({ number: 42 }), { status: 201 });
    },
    () => worker.fetch(post(validBody), env()),
  );
  assert.equal(response.status, 201);
  assert.deepEqual(await response.json(), { ok: true, issueNumber: 42 });
  assert.equal(calls.length, 1);
  assert.equal(calls[0]?.url, "https://api.github.com/repos/ianthella/FoliumNotes/issues");
  const headers = calls[0]?.init.headers as Record<string, string>;
  assert.equal(headers.authorization, `Bearer ${FAKE_TOKEN}`);
  const sent = JSON.parse(String(calls[0]?.init.body));
  assert.deepEqual(sent.labels, ["bug-report", "from-app", "drawing"]);
  assert.equal(sent.title, "[Drawing] Pen stops");
});

test("a category with spaces becomes a hyphenated label", async () => {
  const body = JSON.stringify({ title: "Export fails", category: "Import or export" });
  const calls: string[] = [];
  await withFetch(
    (_url, init) => {
      calls.push(String(init.body));
      return new Response(JSON.stringify({ number: 7 }), { status: 201 });
    },
    () => worker.fetch(post(body), env()),
  );
  assert.deepEqual(JSON.parse(calls[0] ?? "{}").labels, ["bug-report", "from-app", "import-or-export"]);
});

test("an upstream failure returns 502 and never the token", async () => {
  const response = await withFetch(
    () => new Response("server error", { status: 500 }),
    () => worker.fetch(post(validBody), env()),
  );
  assert.equal(response.status, 502);
  const text = await response.text();
  assert.equal(text.includes(FAKE_TOKEN), false);
  assert.deepEqual(JSON.parse(text), { ok: false, error: "upstream_failed" });
});

test("a response without an issue number is treated as an upstream failure", async () => {
  const response = await withFetch(
    () => new Response(JSON.stringify({ message: "created" }), { status: 201 }),
    () => worker.fetch(post(validBody), env()),
  );
  assert.equal(response.status, 502);
});

test("invalid bodies are rejected before GitHub is called", async () => {
  let called = false;
  const response = await withFetch(
    () => {
      called = true;
      return new Response("{}", { status: 201 });
    },
    () => worker.fetch(post("{not json"), env()),
  );
  assert.equal(response.status, 400);
  assert.equal(called, false);
});

test("the sixth report in an hour from one client is refused", async () => {
  const kv = memoryKv();
  const statuses: number[] = [];
  await withFetch(
    () => new Response(JSON.stringify({ number: 1 }), { status: 201 }),
    async () => {
      for (let attempt = 0; attempt < RATE_LIMIT_PER_HOUR + 1; attempt++) {
        const response = await worker.fetch(post(validBody), env(kv));
        statuses.push(response.status);
      }
    },
  );
  assert.deepEqual(statuses.slice(0, RATE_LIMIT_PER_HOUR), [201, 201, 201, 201, 201]);
  assert.equal(statuses[RATE_LIMIT_PER_HOUR], 429);
});

test("the rate limit counts each client separately and resets in the next hour", async () => {
  const kv = memoryKv();
  const now = Date.UTC(2026, 0, 1, 12);
  for (let attempt = 0; attempt < RATE_LIMIT_PER_HOUR; attempt++) {
    assert.equal(await allowRequest(kv, "client-a", now), true);
  }
  assert.equal(await allowRequest(kv, "client-a", now), false);
  assert.equal(await allowRequest(kv, "client-b", now), true);
  assert.equal(await allowRequest(kv, "client-a", now + 3600_000), true);
});

test("the client key hashes the address with the salt and never contains it", async () => {
  const first = await clientKey("203.0.113.7", "salt-a");
  const second = await clientKey("203.0.113.7", "salt-b");
  assert.notEqual(first, second);
  assert.equal(first.includes("203.0.113.7"), false);
  assert.equal(first.length, 64);
});

test("the issue body uses the fixed template with diagnostics collapsed", () => {
  const body = renderIssueBody({
    title: "t",
    category: "Drawing",
    description: "",
    diagnostics: { appVersion: "1.0.0" },
  });
  assert.ok(body.includes("<details>"));
  assert.ok(body.includes("(no description)"));
  assert.ok(body.includes('"appVersion": "1.0.0"'));
  assert.equal(body.includes(FAKE_TOKEN), false);
});
