# Status

Last updated on branch `phase/02-editor`, head `2a94e9f`. Phase 2 (editor) is in progress and NOT complete. Pull request #21 stays draft.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): in progress.
  - CI green on `2a94e9f` (run `52349442047`): build, lint, unit tests; signing dry run; instrumented emulator tests all succeed.
  - Done and CI-verified: `core:ink` stroke model, ink format v1 codec, undo history, eraser hit test, editor canvas with pen, eraser, undo, redo; colour palette (4 colours, stored per stroke); page templates (blank, lined, grid, dotted) drawn under ink; ink persistence to `notes/<id>/ink/<n>.bin`; page files `notes/<id>/pages/<n>.json`; `PageRepository` in `core:data`; restart test `EditorViewModelTest.inkSurvivesARestartOfTheEditor`.
  - Fixed in this session: deprecated `KeyboardArrow*` icons (now AutoMirrored); the fake page repository now keeps each page's template; `OpenNoteTest` waits up to 10 s for the canvas. The emulator failure on `4a7e035` was in `app:connectedDebugAndroidTest`. The CI report did not include the failing assertion, and `2a94e9f` passed without a further code change beyond the 10 s wait and the test fake, so the cause is not confirmed.
  - Not done from section 5 of the phase spec: six pens with their pressure and taper behaviour in the UI, five width steps, global pressure toggle, recent colours, custom colour picker; stroke and pixel eraser UI as a separate tool; ruler UI (geometry is in `core:ink`, not wired); lasso selection and its actions; page add/delete/duplicate/reorder with confirmation, thumbnails and page list; zoom, pan, fit-width and fit-page; palm rejection; autosave (debounced and on background); atomic write crash test; the format byte layout in `docs/FORMAT.md`; the ink format forward-compatibility test (unknown pen IDs load as ballpoint); the instrumented draw, erase, undo, restart test.
- Phase 3 (PDF): not started.
- Phases 4 to 7b: not started.

## Next steps

1. Wire the remaining Phase 2 items listed above, one slice per CI-verified commit.
2. Write `docs/FORMAT.md` byte layout for ink and page files.
3. Add the remaining Phase 2 tests: lasso, undo and redo sequences, forward compatibility, atomic write under simulated crash, and the instrumented draw, erase, undo, restart test.
4. When every Phase 2 gate passes, merge PR #21, update this file, then start Phase 3.

## Known gaps

- Emulator failure on `4a7e035` is unexplained beyond the test name; its report was not in the artifact.
