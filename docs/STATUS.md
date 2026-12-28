# Status

Last updated on branch `phase/02-editor`, head `9bd6e62`. Phase 2 (editor) CI green on `9bd6e62`. Pull request #21 is being marked ready.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): CI green on `9bd6e62`.
  - CI green on `609c20e` (run `52382239672`): static checks (ktlint, detekt, lint, unit tests), instrumented emulator tests, build, and signing dry run all succeed.
  - Fixed: `InkCanvas.trackPointer` read `positionChanged()` after `consume()`, which cleared the move delta. Every stroke kept only its first point, so erasers never hit ink. The change is read before consuming. The erase, undo, and restart instrumented test `DrawEraseUndoRestartTest` now passes with real assertions.
  - Colour palette: eight default colours, recently used colours first, custom colour by six-digit hex, 48 dp swatches with TalkBack labels.
  - Verified in code and tests: ink format v1 codec with unknown pen IDs drawn as ballpoint (`InkCodecTest`), atomic write crash test (`AtomicFileTest`), lasso (`LassoTest`), undo and redo sequences (`InkHistoryTest`, `EditorViewModelTest`), `docs/FORMAT.md` ink byte layout.
  - Library fake: `FakeLibraryRepository` implements `LibraryRepository` only, so it needs no `PageRepository` changes.
  - Diagnostics removed: `GestureDiagnosticTest.kt` deleted, debug fields and semantics block removed from `InkCanvas.kt`.
- Phase 3 (PDF): not started.
- Phases 4 to 7b: not started.

## Phase 2 checks

Checked against code and CI on `9bd6e62` (run `52408693992`), where static checks, all 11 instrumented tests, the build, and the signing dry run pass:

- Six pens with pressure, taper, and finishes; `docs/FORMAT.md` matches `InkCodec` (little-endian, header 10 bytes, stroke 14, point 20) and the pen table.
- Stroke and pixel erasers are separate tools. The pixel eraser split is device-tested (`PensAndToolsTest`).
- Ruler: move, rotate with two fingers, hide, snap (`SNAP_PAGE_MM`), mm and cm (device-tested).
- Lasso: move, duplicate, delete, recolour, each undoable (`LassoAndPagesTest`).
- Pages: add, copy, move, delete with confirmation (`LassoAndPagesTest`); thumbnails and page list in `PageSheet`.
- Templates blank, lined, grid, dotted: `TemplateRules` with unit tests.
- Zoom and palm rejection: `ViewAndPalmTest`. Finger pans and does not draw by default (`OpenNoteTest`).
- Autosave: debounced, flushed on `ON_STOP` (`EditorScreen`).
- Draw, erase, undo, restart: `DrawEraseUndoRestartTest`.

Not audited in this pass: a visual comparison of pen rendering on a device, and a full TalkBack and 48 dp sweep of every control added in Phase 2. These are noted in the PR.

## Next steps

1. Mark PR #21 ready, merge it, and update this file.
2. Start Phase 3 (PDF, brief section 6) on `phase/03-pdf`.

## Known gaps

- Pen rendering has not been compared with the design reference on a device.
- The TalkBack and 48 dp sweep covers the new palette and pen controls only as far as the code and tests show.
