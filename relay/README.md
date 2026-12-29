# FoliumNotes bug report relay

A Cloudflare Worker that receives bug reports from the app and opens one GitHub issue per report.
The app never talks to GitHub directly and never holds a GitHub token.

## Behavior

- Accepts `POST /` over HTTPS only. Other paths return 404, other methods return 405.
- Rejects bodies over 32 KB (413), malformed JSON (400), missing title (400), titles over 100 characters (400),
  descriptions over 2000 characters (400), unknown categories (400), and diagnostics over 8 KB (400).
- Rate limit: 5 reports per client per hour (429). The client key is the SHA-256 of a secret salt plus the
  caller IP, so raw IP addresses are never stored. The counter lives in Workers KV, which is eventually
  consistent, so the limit is a brake against abuse rather than an exact count.
- Creates an issue in `ianthella/FoliumNotes` with labels `bug-report`, `from-app`, and the category label.
- Success returns `{"ok": true, "issueNumber": N}`. Errors return `{"ok": false, "error": "<code>"}`.
  The token and internal error details are never returned.
- Logs contain only a timestamp and an HTTP status code. Report contents are never logged.

## Request body

```json
{
  "title": "Pen stops on page 3",
  "category": "Drawing",
  "description": "Optional text",
  "diagnostics": { "appVersion": "1.0.0", "androidApi": 36 }
}
```

Categories: Drawing, PDF, Folders, Import or export, Other, Crash.

## Deploy (owner steps)

These steps are run once by the owner, from a machine with Node 22 and a Cloudflare account.

1. Create a fine-grained GitHub token:
   - Resource owner: ianthella. Repository access: only `ianthella/FoliumNotes`.
   - Repository permissions: Issues, Read and write. Nothing else.
   - Save the token somewhere safe. It is shown once.
2. Install dependencies and log in to Cloudflare:

   ```
   cd relay
   npm install
   npx wrangler login
   ```

3. Create the KV namespace for rate limiting:

   ```
   npx wrangler kv namespace create RATE_LIMIT
   ```

   Copy the printed `id` into `wrangler.toml`, replacing `REPLACE_WITH_KV_NAMESPACE_ID`.

4. Set the two secrets. Each command prompts for the value, so nothing is typed into shell history:

   ```
   npx wrangler secret put GITHUB_TOKEN
   npx wrangler secret put CLIENT_SALT
   ```

   For `CLIENT_SALT`, use a random string of at least 32 characters (for example from `openssl rand -hex 32`).

5. Run the tests and deploy:

   ```
   npm run typecheck
   npm test          # needs Node 22 or later
   npm run deploy
   ```

6. Confirm the deployed URL matches the one the app uses,
   `https://foliumnotes-relay.goldlol745.workers.dev/`. If Cloudflare gives a different URL, change the
   `BUG_REPORT_ENDPOINT` build constant in the app and the host in `network_security_config.xml`
   together, and record the change in `docs/DECISIONS.md`.

7. Smoke test with a valid body (this creates a real issue, so close it afterwards):

   ```
   curl -sS -X POST https://foliumnotes-relay.goldlol745.workers.dev/ \
     -H 'content-type: application/json' \
     -d '{"title":"Relay smoke test","category":"Other","description":"Safe to close.","diagnostics":{}}'
   ```

## Rotating the token

Create a new fine-grained token, run `npx wrangler secret put GITHUB_TOKEN`, then revoke the old token in
GitHub settings.
