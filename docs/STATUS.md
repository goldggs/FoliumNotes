# Status

Last updated on branch `phase/04-export`, head `d9e0f30`. Phase 4 (export and import) is in progress. Pull request #23 is a draft. CI on `d9e0f30` is green: static checks, detekt, lint, unit tests, the build, the signing dry run, and all instrumented emulator tests (run `52548331913`). Commit `3c7c2a6` is a diagnostic commit with a broken build (non-exhaustive `when`); it was made to bisect a test failure and is kept in history.

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): done and merged into `main` through PR #21 (last Phase 2 commit `84ba34c`).
- Phase 3 (PDF): done and merged through PR #22 (`main` at `41cf569`).
- Phase 4 (export and import): in progress. Status per acceptance criterion is below.
- Phases 5 to 7b: not started.

## Phase 4 status

Verified in code and CI on `d9e0f30`:

- `.fnbackup` export of a folder subtree or the whole library, to a user-chosen file (`BackupTest`, `LibraryImportTest`, `ExportRoundTripTest`).
- `.fnbackup` round trip: export, delete, restore. The PDF note comes back with its `source.pdf` byte for byte (`ExportRoundTripTest`). Ink and page data are compared byte for byte under new IDs (`RestoreBackupTest`, `BackupTest`).
- Import refusals with a plain reason and no change: zip slip, absolute and backslash paths, size and count limits, missing or malformed manifest, wrong version, hash mismatch, file set mismatch, not a library (`BackupTest`, `LibraryImportTest`, `RestoreBackupTest`).
- Import never overwrites: a name taken by a sibling gets a number (`RestoreBackupTest`, `ConflictNames`). A failed publish leaves the library unchanged (`BackupTest`, `RestoreBackupTest`).
- PDF export writes a valid PDF of the note's pages (`ExportRoundTripTest` checks the header and the 200-page count).
- The export and import actions are in the library menus and the top bar overflow.

Not yet verified (Phase 4 gate is not met):

- PNG export has no automated test. `NoteWriter` is internal to `core:data`, and the export needs a SAF folder that a test cannot choose. Verifying it needs a test seam.
- PDF export of ink on top of the page is not tested with real ink. The export test uses an imported PDF with no ink.
- The `.fnbackup` round trip is tested through the repository, not through the file picker UI.
- Detekt has run on the changed modules with exit 0 on the local CLI, including `MIN_PARTS`.
- `docs/FORMAT.md` covers the backup format. Its wording was not reviewed after the export change.
- No device run of the save and open-after-export flow ("Saved to <name>" action).

## Phase 4 next steps

1. Add a PNG export test with a test seam for the folder writer, and a PDF export test with ink.
2. Add a UI test for `.fnbackup` export and import through the library screen.
3. Review `docs/FORMAT.md` against the code.
4. When all items pass in CI: mark PR #23 ready, merge, update this file first, then start Phase 5.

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

1. Phase 3 gaps above carry into later phases as recorded.

## Known gaps

- The Phase 3 gaps above.
- PDF export of ink on top of the page is in progress in Phase 4 and is not yet tested with ink.
- PNG export is not tested (see Phase 4 status).
