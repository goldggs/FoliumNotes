# Status

Last updated on branch `phase/03-pdf`, head `575d1d3`. Phase 3 (PDF) CI green on `575d1d3`: static checks (ktlint, detekt, lint, unit tests), all 32 instrumented emulator tests, the build, and the signing dry run pass (run `52521711863`). Pull request #22 is marked ready and merged once this commit is green.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): done and merged into `main` through PR #21 (last Phase 2 commit `84ba34c`).
- Phase 3 (PDF): all six items in brief section 6.7 are verified in code and CI. Open items are listed under "Phase 3 gaps".
- Phases 4 to 7b: not started.

## Phase 3 checks

Checked against code and CI on `575d1d3` (run `52521711863`). Timing figures come from run `52520549727` on `cab290c`, which ran the same timing test code.

- Import copies the PDF into `notes/<id>/pdf/source.pdf`. The original is never linked or modified: `PdfImportTest` compares the stored copy with the fixture byte for byte after ink is saved and reloaded.
- Pages render with `PdfRenderer` through `PdfPageRenderer` into a fixed 1200 x 1697 box. Rendered pages are cached in `RenderCache` with a byte budget (64 MiB shared); the least recently used page is evicted first (`RenderCacheTest`, unit tests).
- Each PDF page has its own ink layer in `notes/<id>/ink/<n>.bin`, separate from the PDF. Ink survives a restart: `PdfImportTest` and `PdfNoteTest` reload the note in-process after saving (see gaps).
- All six pens, both erasers, the lasso, and the ruler work on PDF pages (`PdfNoteTest`): six strokes, stroke eraser, pixel eraser, lasso delete, ruler shown and a stroke drawn with it.
- Navigation on PDF pages: next and previous page, a finger pan that changes the view and adds no ink, the page list, and the jump-to-page field (page 150 of 200) (`PdfNoteTest`).
- Password-protected and unreadable PDFs show a plain error and leave no note behind (`PdfImportTest`). A stored PDF that can no longer be rendered shows a plain notice and the editor still opens (`PdfDamagedNoteTest`).
- Test fixtures: `corrupt.pdf` is probed as `Unreadable`, `password.pdf` as `PasswordProtected`, `pages200.pdf` as 200 pages (`PdfFixtureTest`).
- Render timing gate on `pages200.pdf` (`PdfFixtureTest`): 200 pages rendered in order, each a cache miss. Measured on CI: median 4 ms, p95 12 ms, max 27 ms, cache 65,164,800 bytes (inside the 64 MiB budget). Thresholds are in `docs/DECISIONS.md` (D68).

## Phase 2 open items, resolved in this phase

- 48 dp touch targets: the device check (`EditorReviewTest`) first found 32 to 40 dp controls. Icon buttons, filter chips, and colour swatches now have a 48 dp minimum, and the check passes on every clickable editor control (D69).
- TalkBack: the same device check confirms every clickable editor control has a text or content description label. This is not a spoken TalkBack pass. A person has not yet listened to the editor with TalkBack on a device.
- Pen rendering against the design reference: not possible with the files in `design/reference/`. They are marketing screenshots of another app and show no FoliumNotes pen strokes. A comparison needs reference renders from FoliumNotes itself, which the owner has not supplied.

## Phase 3 gaps

- The 60 fps pan and zoom Macrobenchmark for a 200-page PDF (`docs/PERFORMANCE.md`, spec 10) is not measured. It needs a benchmark module that does not exist yet. It is not one of the six items in brief section 6.7.
- Ink-survives-restart is tested in-process (activity recreate and a new repository over the same files). A real process kill is not in the device harness (D71).
- The review screenshots (`EditorReviewTest`) are written to the app's external files folder. The CI job pulls them after the test run, but they did not reach the CI artifact. The cause is not confirmed; the likely reason is that the app is removed after the run. They are not evidence yet.
- Pen rendering has not been compared with a FoliumNotes reference on a device (see Phase 2 open items).

## Next steps

1. Phase 3 is complete on this evidence. Mark PR #22 ready and merge it, then start Phase 4 (export and import).
2. Phase 3 gaps above carry into later phases as recorded.

## Known gaps

- The Phase 3 gaps above.
- Export and import are Phase 4 work; PDF export of ink is not implemented.
