# Status

Last updated on branch `phase/02-editor` (Phase 2 in progress, not complete).

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20). CI was green on `ef3057b` before the merge.
- Phase 2 (editor): in progress, NOT complete. Pull request #21 stays draft. CI was green on `5a894de` (run `52186490217`), the head before this session's WIP. Current head `decbef3` is unverified.
  - Done and CI-green on `aabadfa` (slice 1): `core:ink` stroke model, ink format v1 codec, undo history, eraser hit test, the editor canvas with pen, eraser, undo, and redo.
  - Written on `phase/02-editor` after slice 1, NOT compiled, NOT linted, NOT tested, NOT run on CI:
    - `core:ink`: `PageModel.kt` (templates, page units), `PenGeometry.kt` (six pens, pressure, taper, smoothing), `InkHitTest.kt` (eraser and lasso geometry), `StrokeEdits.kt` (pixel and stroke eraser, translate, duplicate, delete, recolour, bounds), `Ruler.kt` (straightedge, snap, ticks), and JVM tests for each.
    - `core:storage`: `AtomicFile.kt` gained a bytes overload with a `beforeMove` crash seam. `PageCodec.kt` reads and writes the page index. `LibraryIndex.setPageCount` is added, with Room and in-memory implementations. `putNote` and `replaceAll` keep the stored page count (D49).
  - Not done: ink persistence to `notes/<id>/ink/`, the page store and its tests, autosave, palm rejection, zoom and pan, the pen and colour picker UI, page navigation and templates in the screen, the ruler and lasso in the UI, instrumented tests, and the ktlint and detekt gates.
  - CI on `8dcf910` (WIP, before the detekt fix): `Build, lint, unit tests` FAILED. The job log is not reachable without auth (403), so the cause is not confirmed. Signing dry run also failed. Instrumented tests were still running.
  - CI on `decbef3` (detekt fix): pushed. Result NOT checked. The unauthenticated GitHub API was rate-limited when this was written.
  - Local checks this session: `core:ink` main compiles with Kotlin 2.3.20 (exit 0). detekt CLI passes on `core:ink` (src, with tests) and `core:storage` (main). Not run: `core:storage` compile (needs Room and KSP), all JVM tests, ktlint, and the instrumented tests.
  - Blocker found in this session: the sandbox has no JDK 21 with `javac` (only the JRE, and no root to install it). Its 2 GB of RAM also ran out during Gradle runs. So no local compile, test, ktlint, or detekt run was possible. The next session must verify on CI first.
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
