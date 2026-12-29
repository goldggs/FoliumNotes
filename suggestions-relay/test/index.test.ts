import { test } from "node:test";
import assert from "node:assert/strict";
import worker, {
  RATE_LIMIT_PER_HOUR,
  allowRequest,
  clientKey,
  isConfigured,
  renderDiscussionBody,
} from "../src/index.ts";

/* Mocks only: no live KV, no live GitHub. The token below is a fake value that must never appear in a response. */

const FAKE_TOKEN = "ghp_fake_token_for_tests_only";
const REPO_ID = "R_test_repo_node";
const CATEGORY_ID = "DIC_test_ideas_category";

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

function env(kv = memoryKv(), overrides: Partial<Record<string, string>> = {}) {
  return {
    RATE_LIMIT: kv,
    GITHUB_TOKEN: FAKE_TOKEN,
    CLIENT_SALT: "suggestion-test-salt",
    REPO_NODE_ID: REPO_ID,
    IDEAS_CATEGORY_ID: CATEGORY_ID,
    ...overrides,
  };
}

const validBody = JSON.stringify({
  title: "Grid snapping",
  category: "Tune something",
  description: "Make the grid finer",
  diagnostics: { appVersion: "1.0.0 (29)" },
});

function post(body: string, ip = "203.0.113.9"): Request {
  return new Request("https://relay.example.test/", {
    method: "POST",
    headers: { "content-type": "application/json", "cf-connecting-ip": ip },
    body,
  });
}

interface Call {
  readonly url: string;
  readonly init: RequestInit;
}

/** Replaces fetch for the duration of [run] and records every call. */
async function withFetch<T>(
  reply: (url: string) => Response,
  run: (calls: Call[]) => Promise<T>,
): Promise<T> {
  const original = globalThis.fetch;
  const calls: Call[] = [];
  globalThis.fetch = (async (input: unknown, init?: RequestInit) => {
    const url = String(input);
    calls.push({ url, init: init ?? {} });
    return reply(url);
  }) as unknown as typeof fetch;
  try {
    return await run(calls);
  } finally {
    globalThis.fetch = original;
  }
}

function graphqlCreated(number: number): Response {
  return new Response(JSON.stringify({ data: { createDiscussion: { discussion: { number } } } }), { status: 200 });
}

test("only POST to the root path is accepted", async () => {
  const get = await worker.fetch(new Request("https://relay.example.test/", { method: "GET" }), env());
  assert.equal(get.status, 405);
  const other = await worker.fetch(
    new Request("https://relay.example.test/x", { method: "POST", body: validBody }),
    env(),
  );
  assert.equal(other.status, 404);
});

test("a valid suggestion creates one discussion through GraphQL and returns its number", async () => {
  await withFetch(
    () => graphqlCreated(7),
    async (calls) => {
      const response = await worker.fetch(post(validBody), env());
      assert.equal(response.status, 201);
      assert.deepEqual(await response.json(), { ok: true, discussionNumber: 7 });
      assert.equal(calls.length, 1);
      assert.equal(calls[0].url, "https://api.github.com/graphql");
      const sent = JSON.parse(String(calls[0].init.body));
      assert.equal(sent.variables.repo, REPO_ID);
      assert.equal(sent.variables.category, CATEGORY_ID);
      assert.equal(sent.variables.title, "Grid snapping");
      assert.match(sent.query, /createDiscussion/);
    },
  );
});

test("the relay never calls the Issues endpoints", async () => {
  await withFetch(
    () => graphqlCreated(8),
    async (calls) => {
      await worker.fetch(post(validBody), env());
      for (const call of calls) assert.equal(call.url.includes("/issues"), false);
    },
  );
});

test("the relay refuses to post while the owner IDs are placeholders, without using quota or GitHub", async () => {
  const kv = memoryKv();
  await withFetch(
    () => graphqlCreated(9),
    async (calls) => {
      const placeholder = env(kv, { IDEAS_CATEGORY_ID: "REPLACE_WITH_IDEAS_CATEGORY_ID" });
      const response = await worker.fetch(post(validBody), placeholder);
      assert.equal(response.status, 503);
      assert.equal(calls.length, 0);
      assert.equal(kv.store.size, 0);
    },
  );
});

test("an empty owner ID counts as not configured", () => {
  assert.equal(isConfigured(env(memoryKv(), { REPO_NODE_ID: "" })), false);
  assert.equal(isConfigured(env()), true);
});

test("a GraphQL error returns 502 and never the token", async () => {
  await withFetch(
    () => new Response(JSON.stringify({ errors: [{ message: "Resource not accessible" }] }), { status: 200 }),
    async () => {
      const response = await worker.fetch(post(validBody), env());
      assert.equal(response.status, 502);
      assert.equal((await response.text()).includes(FAKE_TOKEN), false);
    },
  );
});

test("an HTTP failure from GitHub returns 502", async () => {
  await withFetch(
    () => new Response("server error", { status: 500 }),
    async () => {
      const response = await worker.fetch(post(validBody), env());
      assert.equal(response.status, 502);
    },
  );
});

test("invalid bodies are rejected before GitHub is called", async () => {
  await withFetch(
    () => graphqlCreated(10),
    async (calls) => {
      const bad = JSON.stringify({ title: "x", category: "Drawing", description: "d" });
      const response = await worker.fetch(post(bad), env());
      assert.equal(response.status, 400);
      assert.equal(calls.length, 0);
    },
  );
});

test("the sixth suggestion in an hour from one client is refused", async () => {
  const kv = memoryKv();
  await withFetch(
    () => graphqlCreated(11),
    async (calls) => {
      for (let i = 0; i < RATE_LIMIT_PER_HOUR; i++) {
        assert.equal((await worker.fetch(post(validBody), env(kv))).status, 201);
      }
      const refused = await worker.fetch(post(validBody), env(kv));
      assert.equal(refused.status, 429);
      assert.equal(calls.length, RATE_LIMIT_PER_HOUR);
    },
  );
});

test("the limit counts each client separately", async () => {
  const kv = memoryKv();
  await withFetch(
    () => graphqlCreated(12),
    async () => {
      for (let i = 0; i < RATE_LIMIT_PER_HOUR; i++) await worker.fetch(post(validBody, "198.51.100.1"), env(kv));
      assert.equal((await worker.fetch(post(validBody, "198.51.100.1"), env(kv))).status, 429);
      assert.equal((await worker.fetch(post(validBody, "198.51.100.2"), env(kv))).status, 201);
    },
  );
});

test("the limit resets in the next hour", async () => {
  const kv = memoryKv();
  const hour = 3600 * 1000;
  const key = await clientKey("198.51.100.3", "suggestion-test-salt");
  for (let i = 0; i < RATE_LIMIT_PER_HOUR; i++) {
    assert.equal(await allowRequest(kv, key, 5 * hour + 10), true);
  }
  assert.equal(await allowRequest(kv, key, 5 * hour + 20), false);
  assert.equal(await allowRequest(kv, key, 6 * hour + 20), true);
});

test("the client key hashes the address with the salt and never contains it", async () => {
  const key = await clientKey("203.0.113.44", "pepper");
  assert.match(key, /^[0-9a-f]{64}$/);
  assert.equal(key.includes("203.0.113.44"), false);
  assert.notEqual(key, await clientKey("203.0.113.44", "other-salt"));
});

test("the discussion body uses the fixed template with diagnostics collapsed", () => {
  const body = renderDiscussionBody({
    title: "Grid",
    category: "Other",
    description: "Make it finer",
    diagnostics: { appVersion: "1.0.0" },
  });
  assert.match(body, /\*\*Category:\*\* Other/);
  assert.match(body, /<details>\n<summary>Diagnostics<\/summary>/);
  assert.match(body, /Posted publicly on GitHub by the sender/);
});

test("a backtick run inside diagnostics cannot close the code fence early", () => {
  const body = renderDiscussionBody({
    title: "Grid",
    category: "Other",
    description: "d",
    diagnostics: { file: "```break```" },
  });
  // The fence must be longer than the longest backtick run in the JSON (3), so it is four backticks.
  assert.match(body, /````json\n/);
  assert.match(body, /\n````\n/);
});
