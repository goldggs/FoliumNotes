# Status

Last updated on branch `phase/06-update`, head `be5d901`. Phase 6 (update check and verified install) is complete on this branch. Pull request #25 is a draft. CI on `be5d901` is green: build, lint, unit tests, detekt, instrumented emulator tests, and the signing dry run (run `52579722457`). Merge into `main` follows this update.

Phase 6 fix history on this branch: `07ac155` (feature), `2c53fb8` (annotation target warning), `5b75dec` (consumer and proguard files, lifecycle import), `90e6bb2` (lint ellipsis), `be5d901` (APK permission gate allows `REQUEST_INSTALL_PACKAGES`).

## Current state

- Phase 1 (library): done and merged into `main` as `798692b` (PR #20).
- Phase 2 (editor): done and merged into `main` through PR #21 (last Phase 2 commit `84ba34c`).
- Phase 3 (PDF): done and merged through PR #22 (`main` at `41cf569`).
- Phase 4 (export and import): done and merged through PR #23 (`main` at `34fbc83`), gate met on `efe6eec`.
- Phase 5 (settings): done and merged into `main` as `2afd274` (PR #24).
- Phase 6 (update check and verified install): done on `phase/06-update` (PR #25), CI green on `be5d901`. Merge follows this update.
- Phases 7 to 7b: not started.

## Phase 7b status

- Suggestion composer in `feature/feedback`: category (Missing feature, Tune something, Other), title (required, 100), description (required, 2000), prompt "What would you like to change or add?", diagnostics with the spec defaults. Reachable from Settings "Send a suggestion" and from the report composer ("Send a suggestion instead").
- Preview shows the exact text and the line "This suggestion will be posted publicly in the FoliumNotes Ideas discussions on GitHub." Nothing is sent before "Send suggestion".
- Sending while `SUGGESTIONS_ENDPOINT` is empty shows "Suggestions are not available in this build." and sends nothing. The endpoint stays a placeholder until the owner deploys the relay.
- `suggestions-relay/`: Worker with validation, 5 per hour per hashed client key in its own KV namespace, GraphQL `createDiscussion` in Ideas, fixed template with collapsed diagnostics, 503 while owner IDs are placeholders, mocked tests (Node 22 in CI).
- Tests: `SuggestionTextTest` (defaults, required fields, redaction, exact text, JSON body) and relay tests (22 cases).
- CI: run 52596148390 on `dfef302` is green on all four jobs (build, lint, unit tests, relay typecheck and tests, instrumented tests, signing dry run). PR #27.

Owner steps (not blocking; listed in `suggestions-relay/README.md`):
- Enable Discussions on `ianthella/FoliumNotes` (currently disabled, so nothing can post yet).
- Check the Ideas category exists.
- Create a fine-grained token with Discussions read and write only, and set it as `GITHUB_TOKEN`.
- Create the suggestions KV namespace and paste its ID into `suggestions-relay/wrangler.toml`.
- Set a new `CLIENT_SALT`.
- Paste the Ideas category ID into `IDEAS_CATEGORY_ID`.
- Deploy the Worker, then set `SUGGESTIONS_ENDPOINT` in a release.

Phase 7b gaps (not blocking):
- No instrumented UI test for the suggestion send path. Logic is covered by unit tests only.
- The relay is not deployed, so the app's suggestion send cannot succeed in a real build yet.

## Phase 7 status

- Bug report composer in `feature/feedback`: title (required, 100), category, description (optional, 2000), diagnostics checkboxes with the spec defaults. Preview shows the exact text and the line "This report will be posted publicly on GitHub." Title and description are editable in the preview. Nothing is sent before "Send report".
- Redaction (`Redaction.kt`) runs on every field inside the preview builder: emails, IP addresses, token-like strings, and paths. Paths inside the app folder keep only the part after it.
- Send posts JSON to `BUG_REPORT_ENDPOINT`. Success shows "Report sent. Thank you." and the issue number when returned. Failure shows "Could not send. You can share it instead." and opens the share sheet with the same text as a plain text file (no network needed).
- Entry points: Settings "Report a problem" and the crash notice "Review report" (the crash trace is included and Crash is preselected). The crash trace is cleared only after a successful send.
- Relay (`relay/`): repository moved to `ianthella/FoliumNotes`. Handler tests added with mocked KV and GitHub fetch (`relay/test/index.test.ts`), covering routing, the 5 per hour limit, labels, upstream failure, and token secrecy. Runs in the CI relay job on Node 22.
- Unit tests: redaction cases (`RedactionTest`), preview contents with defaults (`ReportTextTest`), reply parsing (`ReportTransportTest`).
- Decisions D100 to D110 in `docs/DECISIONS.md`.
- CI: run `52586495997` on `b4575ac` is green for all three jobs.

Phase 7 gaps (not blocking):
- Pen width and tool in use are not offered yet (D101). Only the default pen from Settings reaches the report.
- The composer's preview and send path have no instrumented UI test yet. Logic is covered by unit tests only.
- The bug relay is not deployed. `BUG_REPORT_ENDPOINT` points at the owner's workers.dev name, so a real send fails until the owner deploys (owner step in `relay/README.md`).
- The share fallback is not checked on a device.

## Phase 6 status

- Update check: once per process at launch, plus a manual "Check for update" in Settings (D91, D96). Source: `version.json` on the `ianthella/FoliumNotes` latest release (D90).
- Prompt: "FoliumNotes {version} is available. Download and install?" with Install and Not now. Not now is remembered per version code, so a later release prompts again (D92).
- Verification before any install: SHA-256 of the file, the APK's own version code against the listing, the signing certificate against the installed app, no downgrade, and minSdk. Each refusal gives a plain reason and deletes the file (D95).
- Install: the verified APK goes to the system installer through a FileProvider URI. Android shows its own confirmation. `REQUEST_INSTALL_PACKAGES` is declared and allowed by the APK gate (D94, D99). It is requested only when the user accepts an update.
- Offline: a launch check shows a short message once; a manual check shows the failure in Settings. Nothing else is affected (D93).
- Unit tests (no network, fake HTTP and PackageManager): version rules, manifest parsing, SHA-256 (known vector and file), hash mismatch, signer mismatch, downgrade refusal, listing mismatch, minSdk, offline launch and manual checks, Not now persistence across relaunch, install permission wait, and download cleanup.
- Not yet verified on a device: the full download and install path. Nothing is published at the update URLs until the first release (Phase 9), so the check reports "Could not check for updates" until then (D98).

## Phase 5 status

- Settings: theme (system, light, dark with true near-black), default pen and colour, pressure response, finger drawing (off by default), ruler units, export all data, about (version, build number, licences, source link). Check for update and Report a problem rows wait for Phases 6 and 7 (D81).
- Crash notice: the last trace is stored locally and shown on the next launch with "Review report" and "Dismiss". Nothing is sent without review (D82, D83).
- Designed states: Settings has no list or remote data, so empty and loading states do not apply (D89). The only error is a failed export, shown as a snackbar.
- Accessibility: the large-font test (2x) keeps the export button reachable; the palette contrast test runs in unit tests. Reduced motion is honoured (D87).
- Not yet done: the update check (Phase 6), the bug report entry (Phase 7).

## Phase 4 status

Verified in code and CI on `efe6eec` (run `52560979280`):

- `.fnbackup` export of a folder subtree or the whole library, to a user-chosen file (`BackupTest`, `LibraryImportTest`, `ExportRoundTripTest`, `LibraryBackupTest` through the library screen with stubbed pickers).
- `.fnbackup` round trip: export, delete, restore. The PDF note comes back with its `source.pdf` byte for byte (`ExportRoundTripTest`). Ink and page data are compared byte for byte under new IDs (`RestoreBackupTest`, `BackupTest`).
- Import refusals with a plain reason and no change: zip slip, absolute and backslash paths, size and count limits, missing or malformed manifest, wrong version, hash mismatch, file set mismatch, dangling references, not a library (`BackupTest`, `LibraryImportTest`, `RestoreBackupTest`).
- Interrupted import leaves the library unchanged (`RestoreBackupTest`, `BackupTest`).
- Import never overwrites: the restored folder is a new wrapper folder named with a number when taken (D75). Verified in `RestoreBackupTest` and `LibraryBackupTest`.
- PDF export writes a valid PDF of the note's pages with ink on top of the page (`NoteExportTest`, `ExportRoundTripTest`).
- PNG export writes one file per page at 1240 by 1754 pixels, with ink only on its own page (`NoteExportTest`).
- The export and import actions are in the library menus and the top bar overflow. The "Saved to <name>" message has an Open action.
- `docs/FORMAT.md` matches the code (checked in review, and CI green on the same commit).

Known limits, not blocking the gate:

- PNG and PDF export are tested at the repository level. The menu flows for them are not tested on the device. The `.fnbackup` menu flow is.
- The Open action after a save is not device-tested. It opens the saved file with an external viewer.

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
