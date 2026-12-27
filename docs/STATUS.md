# Status

Last updated by the build run on branch `phase/01-library`.

## Current state

- Branch: `phase/01-library`. Latest pushed commit: `899b70e`.
- Pull request: #20 (draft, base `main`). It stays draft. Do not merge.
- CI run `52168991705` on `899b70e`: all three jobs passed.
  - Build, lint, unit tests: success (ktlint, detekt, Android Lint, unit tests, including the 5,000-note scale test and the Turbine ViewModel tests).
  - Instrumented tests (emulator): success.
  - Signing pipeline dry run (throwaway key): success.

## Phase 1 (library): gate not yet met

Done and verified in CI:
- `core:storage` `LibraryStore`, atomic file writes, and the file format reader and writer.
- `core:storage` `LibraryScaleTest`: 5,000 notes listed and searched within budget.
- `core:data` repository, file-backed implementation, preferences, Hilt bindings.
- `feature:library` `LibraryViewModel` with Turbine tests, and `LibraryScreen` (list and grid, search, sort, folders, notes, dialogs, snackbar).

Still open before the PR can leave draft:
1. Room index. Not built. The store reads the files directly and caches a snapshot that is cleared on every write (D43). The brief requires the index to rebuild from the files.
2. MainActivity is not wired to the library screen yet.
3. No instrumented or screenshot test of the library screen (D47). The emulator job runs, but it does not cover this screen.
4. Opening a note from the library is not verified (see D45).

Phase 1 is therefore incomplete. The PR stays draft.

## Phases 2 to 10

Not started. They follow in order from the continuation brief. Phase 7b (suggestions) is in scope: a separate Worker in `suggestions-relay/`, with a token limited to Discussions, posting to the "Ideas" category. It is built and tested without owner-supplied IDs, and placeholders stay visible.

## Deferred to the owner

- Relay deployment (`suggestions-relay/`). Not deployed. It does not block any phase or the release.

## Standing rules in force

- No emojis, no em dashes, no AI features, no secrets in the repo, no tag before Phase 10.
- Release secrets are named `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. The variable is `RELEASE_CERT_SHA256`.
- GitHub Actions is the compiler and test runner. Local Gradle builds are not run. Local ktlint and detekt are used when cheap.
- The GitHub token is read at runtime from the git remote. It is never printed, logged, or committed.
- Every decision is recorded in `docs/DECISIONS.md`, one line with a reason.

## Next steps

1. Build the Room index in `core:storage`. It rebuilds from the files and is covered by a test.
2. Wire MainActivity to the library screen.
3. Add a test that covers the library screen's main paths.
4. Verify opening a note from the library.
5. Re-run CI on every change. Keep PR #20 as draft until all Phase 1 gates pass.
6. Then continue with Phase 2 onward.

## CI history on this branch (for reference)

- `52165495930` on `5414008`: failed. Scale test had a nullable-receiver warning (fatal under `-Werror`), `feature:library` had a deprecated `hiltViewModel` import (also fatal under `-Werror`, which failed the emulator job too), and `core:data` had lint `UseKtx` errors. Fixed in `686a0d0` and `46e4e97`.
- `52166276368`: emulator and signing passed. Static job failed on a transient Maven Central HTTP 429. Re-run without code change.
- `52167783071` on `46e4e97`: failed on a test compile error (`MainDispatcherRule` visibility). Fixed in `899b70e`.
- `52168991705` on `899b70e`: all green.
