# Status

Last updated by the build run on branch `phase/01-library`.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20). CI was green on `ef3057b` before the merge.
- Phase 2 (editor): in progress. First slice on `phase/02-editor`, pull request #21 (draft). It is not merged because Phase 2 is not complete.
  - CI run `52185285439` on `aabadfa`: all three jobs passed (static checks and unit tests, emulator tests, signing dry run).
  - Done in this slice: `core:ink` (stroke model, ink format v1 codec, undo history, eraser hit test, with tests), and the editor canvas with pen, eraser, undo, and redo. Each stroke and each eraser gesture is one undo step (D58).
  - Not done: ink is in memory only (D57). Saving to `notes/<id>/ink/<n>.bin`, the page model and page files, `pageCount` in the index (D49), zoom and pan (D59), lasso, ruler, and more pens.
- Phases 3 to 10: not started.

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

Phase 2 continues on `phase/02-editor` (PR #21). Next: save ink to the note's page files, then the page model, then zoom and pan, then lasso and ruler. The order follows the continuation brief, which is not in this repository.

Phase 7b (suggestions) is in scope: a separate Worker in `suggestions-relay/`, with a token limited to Discussions, posting to the "Ideas" category. It is built and tested without owner-supplied IDs, and placeholders stay visible.

## Deferred to the owner

- Relay deployment (`suggestions-relay/`). Not deployed. It does not block any phase or the release.

## Standing rules in force

- No emojis, no em dashes, no AI features, no secrets in the repo, no tag before Phase 10.
