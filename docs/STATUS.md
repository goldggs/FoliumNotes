# Status

Last updated on branch `phase/02-editor`, head `609c20e`. Phase 2 (editor) is in progress and NOT complete. Pull request #21 stays draft.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): in progress.
  - CI green on `609c20e` (run `52382239672`): static checks (ktlint, detekt, lint, unit tests), instrumented emulator tests, build, and signing dry run all succeed.
  - Fixed: `InkCanvas.trackPointer` read `positionChanged()` after `consume()`, which cleared the move delta. Every stroke kept only its first point, so erasers never hit ink. The change is read before consuming. The erase, undo, and restart instrumented test `DrawEraseUndoRestartTest` now passes with real assertions.
  - Colour palette: eight default colours, recently used colours first, custom colour by six-digit hex, 48 dp swatches with TalkBack labels.
  - Verified in code and tests: ink format v1 codec with unknown pen IDs drawn as ballpoint (`InkCodecTest`), atomic write crash test (`AtomicFileTest`), lasso (`LassoTest`), undo and redo sequences (`InkHistoryTest`, `EditorViewModelTest`), `docs/FORMAT.md` ink byte layout.
  - Library fake: `FakeLibraryRepository` implements `LibraryRepository` only, so it needs no `PageRepository` changes.
  - Diagnostics removed: `GestureDiagnosticTest.kt` deleted, debug fields and semantics block removed from `InkCanvas.kt`.
- Phase 3 (PDF): not started.
- Phases 4 to 7b: not started.

## Remaining Phase 2 checks before the merge gate

These were listed as not done in section 5 of the phase spec. Some are likely present in the editor code, but none is verified against the spec yet:

- Six pens in the UI with pressure and taper behaviour, five width steps, global pressure toggle.
- Stroke and pixel eraser as separate tools in the UI.
- Ruler UI: movable, rotatable, hideable, snapping, mm/cm setting.
- Lasso actions: move, duplicate, delete, recolour, each undoable.
- Page add, delete with confirmation, duplicate, reorder, thumbnails, page list.
- Templates blank, lined, grid, dotted: rendered under ink.
- Zoom: pinch, double-tap fit width, fit page. Palm rejection. Finger drawing off by default.
- Autosave: debounced and on app background.
- Instrumented test for draw, erase, undo, and restart: passes on `609c20e`.

## Next steps

1. Check each item above against the code and tests. Add tests or fix gaps, one CI-verified commit per slice.
2. When every Phase 2 item passes, mark PR #21 ready, merge it, update this file, then start Phase 3.

## Known gaps

- Emulator failure on `4a7e035` is unexplained beyond the test name; its report was not in the artifact.
