# Status

Last updated by the build run on branch `phase/01-library`.

## Current state

- Phase 1 (library) is complete. Gate met in CI on commit `e5b7db1`.
- Pull request: #20 (base `main`). Marked ready and merged once the docs commit on this branch passed CI.
- CI run `52179794081` on `e5b7db1`: all three jobs passed (after one re-run of the emulator job, see below).
  - Build, lint, unit tests: success (ktlint, detekt, Android Lint, unit tests, including the 5,000-note scale test, the rebuild-safety test, and the Turbine ViewModel tests).
  - Instrumented tests (emulator): success (library Compose tests, index instrumented tests, end-to-end open-note test).
  - Signing pipeline dry run (throwaway key): success.

## Phase 1 (library): done

- `core:storage` Room index (D48 to D50). The index is the read path for listing and search. It rebuilds from the files when it is stale or its ids do not match the directories. A JVM test proves a rebuild never deletes or rewrites source files.
- `core:storage` `LibraryStore`: atomic file writes, the format reader and writer, and the scale test (5,000 notes listed and searched within budget).
- `core:data` `FileLibraryRepository`: Hilt singleton with one index database, and a public test-seam constructor (D51, D52).
- `feature:library`: `LibraryViewModel` with Turbine tests, and `LibraryScreen` (list and grid, search, sort, folders, notes, dialogs, snackbar). Opening a note emits its id to the host (D53).
- `feature:editor`: placeholder editor (title and a "canvas unavailable" message only). Real editing is Phase 2.
- `app`: `MainActivity` hosts the library and the editor, with the opened note saved across configuration changes.
- Tests: Compose tests for the library (empty state, folder navigation, note open) and an end-to-end test from library to editor and back (D54).

### Fixes made while bringing Phase 1 to green

- Missing `getValue` import for delegated state in `EditorScreen`.
- Room's `MultiInstanceInvalidationService` is removed from the merged manifest, because background services are not allowed (D55).
- Compose test rules moved to `junit4.v2`, because `-Werror` makes deprecation warnings fatal.
- One emulator job failed on Maven Central HTTP 429 (Too Many Requests) while resolving `kotlinx-serialization-json`. This is a registry rate limit, not a code failure. The failed job was re-run and passed.

## Phases 2 to 10

Phase 2 (editor) starts on `phase/02-editor` after the merge. The order follows the continuation brief.

Phase 7b (suggestions) is in scope: a separate Worker in `suggestions-relay/`, with a token limited to Discussions, posting to the "Ideas" category. It is built and tested without owner-supplied IDs, and placeholders stay visible.

## Deferred to the owner

- Relay deployment (`suggestions-relay/`). Not deployed. It does not block any phase or the release.

## Standing rules in force

- No emojis, no em dashes, no AI features, no secrets in the repo, no tag before Phase 10.
