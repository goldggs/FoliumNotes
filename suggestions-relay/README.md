# FoliumNotes suggestions relay

A Cloudflare Worker that receives "Send a suggestion" posts from the app and opens one
GitHub Discussion in the **Ideas** category of `ianthella/FoliumNotes`. It is the
suggestions counterpart of `relay/` (bug reports) and follows the same security posture.

The app never holds a GitHub token. The Worker holds it as a secret.

## Behaviour

- Accepts `POST /` only. Other paths return 404, other methods return 405.
- Rejects bodies over 32 KB. Title is required (max 100 characters). Description is required
  (max 2000). Category must be one of `Missing feature`, `Tune something`, `Other`.
  Diagnostics must be a JSON object of at most 8 KB.
- Rate limit: 5 suggestions per hashed client key per hour. The key is
  `SHA-256(CLIENT_SALT + ":" + caller IP)`, so raw addresses are never stored. Counters live in
  this Worker's own KV namespace, separate from the bug relay. KV is eventually consistent, so the
  limit is a brake against abuse, not an exact counter.
- Creates the discussion with the GraphQL `createDiscussion` mutation, using the repository node ID and
  the Ideas category ID from `wrangler.toml`. It never calls the Issues endpoints.
- The body uses a fixed template. Diagnostics are inside a collapsed `<details>` block.
- Logs contain a timestamp and a status code only. Suggestion text is never logged.
- Never returns the token. Responses are `{ "ok": true, "discussionNumber": N }` on success or
  `{ "ok": false, "error": "<code>" }` on failure.
- While `REPO_NODE_ID` or `IDEAS_CATEGORY_ID` still starts with `REPLACE_`, the Worker returns 503
  `not_configured` and posts nothing. It does not use rate-limit quota either.

## Status codes

| Status | Error code | Meaning |
| --- | --- | --- |
| 201 | none | Discussion created. |
| 400 | `not_json`, `not_object`, `title_missing`, `title_invalid`, `title_too_long`, `category_unknown`, `description_missing`, `description_too_long`, `diagnostics_invalid`, `diagnostics_too_large` | Payload rejected. |
| 404 | `not_found` | Wrong path. |
| 405 | `method_not_allowed` | Not a POST. |
| 413 | `body_too_large` | Body over 32 KB. |
| 429 | `rate_limited` | More than 5 in the hour for this client. |
| 502 | `upstream_failed` | GitHub did not confirm the discussion. |
| 503 | `not_configured` | Owner IDs still placeholders. |

## Tests

Tests use mocks only: an in-memory KV and a replaced `fetch`. No live GitHub or KV is called.

```
npm install
npm run typecheck
npm test      # needs Node 22 (node --experimental-strip-types)
```

CI runs the same three commands in the "Suggestions relay unit tests" step.

## Owner setup (not done by the build)

Each step below is an owner action. None of them blocks the app build or tests.

1. **Enable Discussions** on `ianthella/FoliumNotes`: Settings > General > Features > Discussions.
   Discussions are currently disabled, so nothing can be posted until this is on.
2. **Check the Ideas category.** GitHub creates a default "Ideas" category when Discussions is enabled.
   If it is missing, create it under Discussions > Categories.
3. **Create a fine-grained token** at github.com/settings/personal-access-tokens:
   - Resource owner: `ianthella`. Repository access: only `ianthella/FoliumNotes`.
   - Repository permissions: **Discussions: Read and write**. Grant no other permission (in particular, no Issues).
   - Store it with `npx wrangler secret put GITHUB_TOKEN`. Do not commit it.
4. **Create the KV namespace:** `npx wrangler kv namespace create RATE_LIMIT`. Paste the printed `id`
   into `wrangler.toml` in place of `REPLACE_WITH_SUGGESTIONS_KV_NAMESPACE_ID`.
   Use a namespace of its own, not the bug relay's.
5. **Create a new salt:** `openssl rand -hex 32`, then `npx wrangler secret put CLIENT_SALT`.
   Do not reuse the bug relay's salt.
6. **Get the Ideas category ID.** Paste the `REPO_NODE_ID` (already set to `R_kgDOWjpPgg`, the
   repository node ID) and then look up the category ID with:

   ```graphql
   query {
     repository(owner: "ianthella", name: "FoliumNotes") {
       discussionCategories(first: 25) { nodes { id name } }
     }
   }
   ```

   Copy the `id` of the node named "Ideas" into `IDEAS_CATEGORY_ID` in `wrangler.toml`.
7. **Deploy:** `npx wrangler deploy`. Then set `SUGGESTIONS_ENDPOINT` in
   `core/common/src/main/kotlin/io/github/ianthella/foliumnotes/core/common/Endpoints.kt` to the deployed
   URL in a release build. While it is empty, the app shows "Suggestions are not available in this build."
