# Decisions

Every choice made where the build specification was silent, with a one-line reason.
Entries are added as work proceeds. Newest entries go at the bottom of their section.

## Toolchain

| # | Decision | Reason |
|---|---|---|
| D1 | Android Gradle Plugin 9.5.3 | Latest stable AGP found on Google Maven (9.6.0 is alpha or rc only). |
| D2 | Kotlin 2.3.20, not 2.5.0 | KSP 2.3.16, the newest KSP, is built against Kotlin 2.3.20. No KSP release targets Kotlin 2.5.0, and KSP is needed for Hilt and Room. Revisit when KSP publishes a 2.5 line. |
| D3 | KSP 2.3.16 | Newest published KSP, matches D2. |
| D4 | Hilt 2.61 | Newest published Hilt on Maven Central. |
| D5 | Compose BOM 2026.12.00 | Latest BOM found on Google Maven. |
| D6 | Gradle 9.9.4 | Latest Gradle release available from services.gradle.org. |
| D7 | compileSdk 37, targetSdk 37 | Android 17 (API 37) is the current stable API per developer.android.com. Google Play requires targetSdk 36 or higher from 31 Aug 2026, so 37 satisfies it. |
| D8 | minSdk 29 | Specified by the build spec (Android 10). |
| D9 | JDK 17 bytecode target, built with JDK 21 | JDK 21 is the toolchain available in CI and locally. 17 bytecode keeps the app compatible with common tooling. |
| D10 | Convention plugins in `build-logic` | Required by spec 2.1. One place for SDK, lint, and warnings-as-errors settings. |
| D11 | Version catalog duplicated in `build-logic/gradle/libs.versions.toml` | Convention plugins cannot read the root catalog. Versions are kept identical. |

## Build and quality

| # | Decision | Reason |
|---|---|---|
| D12 | `allWarningsAsErrors = true` in Kotlin convention plugin | Spec 2.2. |
| D13 | Lint `abortOnError` and `warningsAsErrors`, no baseline files | Spec 2.2. |
| D14 | ktlint via the Gradle plugin, detekt with `config/detekt/detekt.yml` | Spec 2.2 requires both, committed. |
| D15 | Release minification enabled for `:app` only | Library modules ship no APK, so R8 there adds time without size benefit. |

## Product

| # | Decision | Reason |
|---|---|---|
| D16 | Literata as the one bundled typeface | A reading serif suits note-taking. Bundled as a res font (SIL OFL), no remote font. Spec 3 forbids system or Inter/Roboto by reflex. |
| D17 | No dynamic (Material You) color | Keeps the palette fixed so the accent and semantic colors mean the same thing on every device. |
| D18 | Single launcher activity, Compose only | Spec 5 and 2.3. Navigation contracts live in `:core:navigation`. |
| D19 | `REQUEST_INSTALL_PACKAGES` not yet declared | Requested only when the user accepts an update (spec 8). Added together with the update install flow, not before. |
| D20 | `allowBackup="false"` and empty data extraction rules | Spec 11. The user's export is the backup mechanism. |
| D21 | Network security config allows only github.com, objects.githubusercontent.com, and the relay host | Spec 11. Cleartext denied everywhere. |
| D22 | Bug report relay on the Cloudflare free tier using KV for the rate counter | Spec 9.4 allows a Worker KV counter. KV is eventually consistent, so the limit is a brake, not an exact count. |
| D23 | Relay rate limit: 5 reports per hashed client key per hour | Spec 9.4 asks for a documented limit. The client key is SHA-256 of salt plus IP, so raw IPs are never stored. |
| D24 | Relay category label is the category name lowercased with spaces as hyphens | Spec 9.4 says category as a label. Example: "Import or export" becomes `import-or-export`. |
| D25 | Relay accepts Content-Length and body size up to 32 KB exactly | Spec 9.4. |
| D26 | Version code scheme: major * 10000 + minor * 100 + patch | Gives 10000 for v1.0.0 and always increases. Spec 14 requires an increasing code derived from the tag. |

## Build pipeline (resolved during CI setup)

| # | Decision | Reason |
|---|---|---|
| D27 | Gradle wrapper jar and gradlew script are the official files from the Gradle v9.9.4 tag | The gradle/actions wrapper validator rejects any other jar. The local sandbox could not run `gradle wrapper` within its memory limit, so the files were taken from the tag directly. |
| D28 | Relay typecheck covers `src/` only; tests run under Node 22's built-in test runner | Node test typings conflict with the Workers typings in one project. The tests still run in CI with `--experimental-strip-types`. |
| D29 | Lint check GradleDependency is disabled | It reports any dependency that is not the newest release, which would block every build on version age. Dependabot opens update pull requests weekly instead (spec 11). Other lint checks stay errors. |
| D30 | Compile SDK is 37.1 (`release(37) { minorApiLevel = 1 }`) | The Compose BOM 2026.12.00 AAR metadata requires compile SDK 37.1 or later. |
| D31 | Compose compiler plugin and `buildFeatures.compose` are enabled per module, not for every Android module | The Compose compiler fails on modules that have no Compose runtime (for example core:common). |
| D32 | APK checks allow `androidx.profileinstaller.ProfileInstallReceiver` and the app-scoped DYNAMIC_RECEIVER permission | Both are added by AndroidX libraries. Neither runs background work. Any service, or any other receiver, fails the build. |

## Still open

| # | Gap | Plan |
|---|---|---|
| D33 | OWASP Dependency-Check, SBOM generation, and Macrobenchmark are not configured. | Tracked in ROADMAP.md under "Build gates still to add". |
| D34 | No v1.0.0 tag. The app is a shell, so a release would publish an app that does not do what the spec describes. | Owner decision. See the final report. |

## Continuation run, Phase 0

| # | Decision | Reason |
|---|---|---|
| D35 | Release secrets are named `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Continuation prompt D-E. Applied in release.yml and RELEASING.md. |
| D36 | Signing dry run runs on every pull request and push, with a key generated and deleted inside the job | Proves the signing path without touching the real key (continuation Phase 0). It never publishes. |
| D37 | KV namespace ID for the rate limiter is committed in relay/wrangler.toml | Continuation D-G. The ID is an identifier, not a secret. |

## Continuation run, Phase 1

| # | Decision | Reason |
|---|---|---|
| D38 | `LibraryStore` carries `@Suppress("TooManyFunctions")` | It is the only write path for the file-backed library, so the rules (naming, moves, deletes, duplicates) stay in one place. Splitting it would spread the invariants across classes. |
| D39 | `guarded()` in `LibraryStore` carries `@Suppress("SwallowedException")` | Raw exception text is never shown to users (spec section 11). Only a category (`FailureReason`) is kept, so the exception is deliberately not forwarded. |

## Continuation run, Phase 1 (library, completion)

| # | Decision | Reason |
|---|---|---|
| D40 | `LibraryViewModel` carries a file-level `@Suppress("TooManyFunctions")` | It is the single owner of library actions for one screen. Splitting it now would mean inventing use-case classes with no second caller. Remove when the editor adds its own state model. |
| D41 | `LibraryRepository` and `FileLibraryRepository` carry `@Suppress("TooManyFunctions")` | One method per library operation (spec 7.1). Each method is a thin call to the store; the contract is clearer as one interface. |
| D42 | `LibraryScreen.kt` carries a file-level `@Suppress("TooManyFunctions")` | The screen's small composables and menus belong together until the editor adds more screen files. Remove when they are split by area. |
| D43 | REVERSED by D48. The Room index is built in Phase 1, as the continuation brief and spec 7.4 require. | Owner instruction. Keeping it out of Phase 1 would leave listing and search reading every file. |
| D44 | View mode and sort order are stored in SharedPreferences, not DataStore | Chosen for this phase because the values are read synchronously at startup. DataStore (already in the catalog) remains the alternative if a later phase needs async or typed storage. |
| D45 | Importing a PDF reports `ImportUnavailable` in Phase 1 | PDF import is Phase 3. The library shows a message instead of doing nothing. Opening a note from the library is not verified in this phase and is tracked in docs/STATUS.md. |
| D46 | The 5,000-note test is a JVM test of `LibraryStore` with a directly written fixture, and budgets are generous (15 s load, 2 s search) | Local hardware is slow and CI runners vary. The test catches accidental quadratic work. Real device timing belongs to the Phase 8 benchmarks. |
| D47 | The library screen has no instrumented or screenshot test yet | Deferred to Phase 8 (instrumented harness) and Phase 9 (screenshot tests). Gap recorded in STATUS.md. |

## Continuation run, Phase 1 (Room index, note open, UI tests)

| # | Decision | Reason |
|---|---|---|
| D48 | The Room index is built in `core:storage` and is the read path for listing and search. Files stay the source of truth. Writes are validated against the index, not against a read of every file. The index is checked against the folder directories once per store instance, and rebuilt when it is stale or its ids do not match. | Owner instruction and spec 7.4. A write no longer reads every file, and listing 5,000 notes does not read 5,000 files. The directory check catches folders added or removed outside the app. It does not catch in-place edits made outside the app. |
| D49 | The index stores `pageCount` for each note. It is 0 until pages exist. Phase 2 must fill it when it adds pages. | Spec 7.4 lists page counts as index data. No page model exists before Phase 2. |
| D50 | The index database lives in the app's databases folder, not in the library folder. A schema change uses a destructive fallback that drops only the index tables. The next read rebuilds them. | Spec 7.4: a rebuild never deletes source files. Keeping the index outside the library folder makes that true by construction. |
| D51 | `FileLibraryRepository` is a Hilt singleton. The index database opens once per process. | Room keeps one open connection per database file. A repository per screen would leak connections. |
| D52 | `FileLibraryRepository(context, root, databaseName)` is public as a test seam. UI tests use it so that each test has its own library folder and index database. | Tests must not depend on data left by earlier tests. Production code uses the Hilt constructor. |
| D53 | Opening a note routes to the editor screen, which shows the note's title and says the drawing canvas is not available in this build. The canvas is Phase 2 work. | Owner requirement that opening a note works in Phase 1. The message states a fact and does not describe a future release. |
| D54 | Phase 1 checks: an instrumented index test with 5,000 notes (search expects 111 matches), Compose UI tests for the empty state, folder navigation, and note open, and an end-to-end test from the library to the editor. | Gates in continuation section 4. The emulator job runs them. |
| D55 | The merged manifest removes `androidx.room.MultiInstanceInvalidationService` with `tools:node="remove"`. | Room's runtime declares the service. The app does not enable multi-instance invalidation, so it never starts. Spec 12 and the manifest gate forbid background services. |
| D56 | Pen ID 1 is the ballpoint. It is the only pen this build draws. Pen IDs are part of the ink format and never change. | FORMAT.md keeps unknown IDs as ballpoints with their data, so a newer build's pens survive. |
| D57 | The canvas takes the place of the Phase 1 placeholder (D53). Ink lives in memory in the editor and is not yet written to `notes/<id>/ink/<n>.bin`. Saving is the next Phase 2 step. | Saving needs the page model and the page file writer. Building the drawing first keeps each step small and tested. |
| D58 | An eraser gesture is one undo step. Eraser removes whole strokes within 24 canvas pixels of the finger, not part of a stroke. | One gesture per undo step matches how people expect undo to work. Partial erase needs stroke splitting, which is not in this phase. |
| D59 | Canvas coordinates are screen pixels at zoom 1. There is no zoom or pan yet, and stroke width is in pixels. | Page coordinates and zoom come with the page model in the next steps. |
| D60 | Palm rejection holds off finger touches for 1000 ms after the last pen or mouse event. A pen that goes down during a palm contact still draws. The device test uses its own 1500 ms constant, because the feature module's `PalmRejection` is internal. | A resting palm usually lands within a second of the pen. The test needs a margin wider than the app's constant to stay stable on slow emulators. |
| D61 | Template marks are laid out by `TemplateRules`, not inside `drawTemplate`. Spacing is 5 mm (`STEP_MM`). Lined and grid rules repeat every step, grid adds vertical rules, dotted puts a dot at each grid crossing. | Layout is plain arithmetic, so it can be unit tested without a canvas. |
| D62 | The pixel eraser cuts each stroke where it enters and leaves the eraser circle. Pieces end on the circle edge, and a piece with fewer than two points is dropped. One gesture is one undo step. | The earlier cut kept single points on each side, so a segment that crossed the circle lost the whole stroke. This was confirmed on the emulator. |
| D63 | A lasso move keeps the moved strokes selected. Erasing still clears the selection when it starts. | Ending a move with an empty selection hid the selection actions after each move. |
| D64 | Device tests scroll rows that may be below the fold before tapping them, and dismiss the page list sheet with Back, the way a user does. | The library is a lazy list that grows as tests add notes. The page list is a bottom sheet with no back button, and a tap on the editor's back arrow leaves the note. |
| D65 | A PDF note has one page per PDF page. Pages cannot be added, copied, moved, or deleted in a PDF note. Ink goes on per-page layers in `notes/<id>/ink/<n>.bin`. | The page is the PDF page. Changing the page list would change what the PDF means. |
| D66 | Import copies the PDF into `notes/<id>/pdf/source.pdf` and never writes to it again. A failed import deletes the new note, so no half-made note stays in the library. | The original file must never change, and a failed import must leave nothing behind. |
| D67 | Rendered PDF pages use a fixed 1200 x 1697 white box, scaled to fit and centred, with one shared 64 MiB budget. Evicted bitmaps are not recycled; the garbage collector frees them. | A fixed box keeps the budget predictable. Recycling is not needed for correctness. |
| D68 | The render timing gate on the 200-page fixture is: median under 150 ms and p95 under 400 ms, with the cache inside its budget. These thresholds were chosen for this phase, not taken from the brief. The 60 fps pan and zoom Macrobenchmark in PERFORMANCE.md is not measured. | The brief names the timing gate but gives no number. Measured on CI: median 4 ms, p95 12 ms, max 27 ms. |
| D69 | Every editor control has a touch target of at least 48 dp, checked on the device for each clickable node. Icon buttons, filter chips, and colour swatches get a 48 dp minimum; the swatch padding that sat inside the clickable area is removed. | The Phase 2 48 dp check found 32 to 40 dp controls. |
| D70 | Test PDF imports go through the app's own repository, reached by `LibraryTestAccess` (an entry point in app main sources). The import rule runs before the activity starts. | A second repository writes an index the running app does not see. The library view model loads when it is created and survives an activity recreate. |
| D71 | Ink survival across restart is tested in-process: the activity is recreated and a fresh repository reads the same files. A process kill is not part of the device harness. | Recorded as a gap: the test does not kill the process. |
| D72 | An unreadable or password-protected PDF on import shows a plain message (`error_pdf_password`, `error_pdf_unreadable`) and leaves no note. A stored PDF that can no longer be rendered shows `pdf_page_unreadable` above the page controls and the editor still opens. | The brief asks for a plain error and no crash, with no special UI. |
| D73 | The empty library shows one Import PDF action, in the bottom bar. The empty state no longer repeats it. | Two identical actions on one screen confused the empty-state test and the user. |
| D74 | `.fnbackup` import is in the library's top bar overflow menu, not the bottom action row. | The bottom row with four buttons wrapped its labels, the bar grew, and the library list lost its last rows on the device (the list tests failed). |
| D75 | Import into a new folder is the default. Restore puts the whole backup under one new wrapper folder, named with `ConflictNames`, so nothing is overwritten. | Spec 7.3 asks for a new folder by default and forbids silent overwrite. |
| D76 | Instrumented tests that add notes to the shared library delete them in teardown. | The emulator library persists across test classes; leftover notes pushed later tests' notes off the screen and shifted the "Imported PDF (n)" names. |
| D77 | A backup folder that is imported keeps its parent outside the archive. The import check exempts the wrapper folder's parent only. | The wrapper's parent is the chosen target, which is not in the archive by design. Every other dangling parent or note folder is still refused, so no item moves silently. |
| D78 | A restored backup is named from its file name without `.fnbackup`, not from the PDF title rule. Without a usable name it is "Restored backup". | The PDF title rule gave "Imported PDF" to backups, and the copy then shared a name with PDF notes. |
| D79 | Settings live in one SharedPreferences file (`app_settings`), read once into a StateFlow that every screen collects. | A change in Settings must reach the library, the editor, and the theme at once, without a restart. |
| D80 | Finger drawing is off by default. When it is on, one finger draws with the current tool, and pan and zoom with a finger need it off. | Spec 6.9 sets the default off, and a finger that draws cannot also pan; the trade-off is stated on the Settings screen. |
| D81 | Settings has no "Check for update" or "Report a problem" row until Phases 6 and 7 build them. | A row with no feature behind it would be a dead button, and each row belongs to its own phase. |
| D82 | "Review report" in the crash notice shows the stored trace on this device. Sending waits for the Phase 7 composer. | Spec 6.10 requires a review step before anything is sent, so the trace stays on the device until then. |
| D83 | The crash trace holds the thread name, the Android API level, and the stack trace, and is capped at 64 KB. | The stored report holds no note content and stays small. |
| D84 | The source link points at `ianthella/FoliumNotes`, the repository the owner now uses. | The link must open the real source; the owner moved the repository. |
| D85 | The ink palette moved to `core:ink`, so Settings and the editor share one definition. | Feature modules must not depend on each other, and both need the palette. |
| D86 | Third-party licences are bundled as text: the Apache License 2.0 (copied from apache.org) and the Literata OFL 1.1 text. The list is by licence family. | Apache 2.0 section 4 requires a copy of the licence with redistributed work, and every dependency is Apache 2.0 or OFL 1.1. |
| D87 | The app has no animations, so reduced motion is honoured by default. | Spec 12 requires reduced motion to be honoured, and nothing moves except in response to a tap. |
| D88 | Export all data uses the Phase 4 whole-library backup, with the same "Saved to" message and Open action. | One export path serves both the library and Settings. |
| D89 | Settings has no empty or loading state. Its values load synchronously from one StateFlow, and its only error is a failed export, shown as a snackbar. | Settings has no list or remote data, so an empty or loading state would show nothing real. The error that can happen is covered. |
| D90 | The update check reads the releases of `ianthella/FoliumNotes`, not the repository named in spec 8 (which had moved, D84). | The repository moved to ianthella (D84). The APK must come from the repository that publishes it. |
| D91 | The update logic lives in `core:update`. The prompt is in `feature:update`, and the Settings row is in `feature:settings`. | Feature modules may not depend on each other, and Settings and the root prompt both need the same state. |
| D92 | "Not now" stores the version code it was chosen for. A launch check prompts again only for a higher version code. A manual check always offers an available update. | Spec 8 brings the prompt back on the next launch that finds a newer version, so a dismissed version stays quiet while a later release is offered. |
| D93 | An offline launch check shows a short toast, once. A manual check shows the failure as a line in Settings. | Spec 8 says to show "Could not check for updates" and carry on. A toast is visible without a dialog, and Settings holds the manual result. |
| D94 | `REQUEST_INSTALL_PACKAGES` is declared in the manifest. The app checks it only after the user taps Install, then opens the Android setting if it is not granted. | Android has no run-time request for this permission, so the declaration is the only option, and the explanation appears at the moment of acceptance. |
| D95 | The verifier checks the file hash, the APK's own version code against the listing, the signing certificate against the installed app, that the version is newer, and minSdk. | Spec 8 requires the first four checks. minSdk gives a plain reason before the system installer refuses the APK. |
| D96 | The check runs once per process. Downloads are capped at 200 MiB and version.json at 64 KiB. A refused file is deleted at once. | One check per launch survives rotation. The caps bound memory and disk use. A refused file must never be installed later by mistake. |
| D97 | `release-assets.githubusercontent.com` is allowed in the network security config. | GitHub may send release downloads to this host, and the download would be blocked without it. Only GitHub hosts are added. |
| D98 | Until the first release publishes version.json and the APK (Phase 9), the check reports "Could not check for updates". | The endpoints do not exist yet, so this is the honest result rather than a fake "up to date". |
| D99 | The APK permission gate allows `REQUEST_INSTALL_PACKAGES`, and no other new permission. | Spec 8 requires this permission for the verified update install. The gate exists to catch unexpected permissions, and this one is expected. |
| D100 | Report entry points are Settings "Report a problem" and the crash notice "Review report". MainActivity wires both to the composer in `feature:feedback`. | Feature modules cannot depend on each other, so the host app passes the callbacks. |
| D101 | The composer gets the default pen from Settings only. Pen width and tool in use are not offered yet. | The live editor state is not passed to the composer in Phase 7. Revisit in a follow-up. |
| D102 | Log lines come from this process only (`logcat --pid`), cut to the last 50 lines and 6000 characters. | The relay rejects diagnostics over 8 KB, so the log must stay small. |
| D103 | A diagnostic with no value on the current screen is not offered, so page, stroke, and note checkboxes are hidden when the report opens from Settings. | Showing a checkbox with no value would be misleading. |
| D104 | Redaction runs inside the preview builder. Edited preview text and every diagnostic value pass through it before the exact text is shown or sent. | No field can bypass redaction, including text edited in the preview. |
| D105 | Paths inside the app's own folders keep only the part after the app folder (`app:/...`). Other paths become `<path>`. | The app folder names help diagnosis; anything outside the app can reveal private file locations. |
| D106 | The crash trace is cleared only after a successful send that included it. The notice stays until the report is sent or dismissed. | A failed send must not lose the trace. |
| D107 | The share fallback writes the same text to the cache folder `feedback/` through a FileProvider, with no network. | The spec requires a share fallback that works when sending fails. |
| D108 | Every failure (network, HTTP error, rate limit, bad reply) shows the same message with no detail. | No relay error text reaches the user or logs. |
| D109 | The composer starts with category Other, or Crash when opened from the crash notice. | The crash path needs no extra choice; Other is the neutral default. |
| D110 | The relay repository is now `ianthella/FoliumNotes`. Relay handler tests use mocked KV and GitHub fetch and run in the CI relay job on Node 22. | The repository was renamed; local tests need no live services. |
| D111 | Suggestions use their own Worker, KV namespace, and `CLIENT_SALT`, separate from the bug relay. | A leak or quota problem in one relay must not affect the other, as the spec requires. |
| D112 | The suggestion relay returns 503 `not_configured` and posts nothing while `REPO_NODE_ID` or `IDEAS_CATEGORY_ID` starts with `REPLACE_`. | Fail closed: a deploy with placeholders cannot post to the wrong place or spend quota. |
| D113 | The suggestion composer shows pen, width, and tool as one row, default off. | Matches the spec list and the combined value the report composer already builds; no new pen data is added. |
| D114 | Back from a suggestion opened from the report composer returns to that report composer; from Settings it returns to Settings. | The user keeps their place in the flow they came from. |
| D115 | The relay sends no labels; the category is in the discussion body. | `createDiscussion` takes no labels, and Ideas discussions are already grouped by category. |
| D116 | Suggestion description is required (max 2000), while bug report description stays optional. | The spec makes a suggestion's description required. |
| D117 | `REPO_NODE_ID` lives in `wrangler.toml` as a public variable; `GITHUB_TOKEN` and `CLIENT_SALT` are secrets. | Node IDs are not secret; the token and salt must never be committed. |
| D118 | Settings feedback routes are grouped in `FeedbackRoutes` so `settingsActions` stays under the detekt parameter limit. | Keeps the parameter list short without changing behaviour. |
| D119 | The bug relay's `wrangler.toml` comment now names `ianthella/FoliumNotes`, not the earlier owner's path. | The repository was renamed (D110); the comment was stale. |
| D120 | The startup signature check compares the installed certificate digest with `RELEASE_CERT_SHA256` embedded from a Gradle property. Debug builds are skipped, an empty value is "not checked", and an unreadable certificate never warns. | Spec 11 requires a plain warning on mismatch only, with no effect on offline use. |
| D121 | After signing, `release.yml` also compares the signed APK's certificate digest with the `RELEASE_CERT_SHA256` variable. | A wrong keystore would otherwise publish a release that the startup check then flags to every user. |
| D122 | The release workflow stops with a clear message when the `RELEASE_CERT_SHA256` variable is missing, before any build starts. | Spec 11 requires a clear failure until the owner sets the variable. |
| D123 | OWASP Dependency-Check runs as `dependencyCheckAggregate` and fails on CVSS 7.0 or higher in the release runtime classpath. `NVD_API_KEY` is optional. | Spec 11 requires failing on high and critical CVEs. Without a key, the first NVD download is slow, so the owner should add the secret. |
| D124 | The SBOM is CycloneDX JSON for the release runtime classpath, generated by CI and attached to every release as `FoliumNotes.sbom.json`. | Spec 11 requires an SBOM attached to each release. |
| D125 | The stroke latency harness measures injected input to canvas idle. It is a software proxy, logged on every run, and gated at 16 ms only with `strokeGate=true` on the reference device. | An emulator with software rendering cannot show the pen-tip target, and a gate there would fail on noise. |
| D126 | The memory soak runs only in the nightly workflow. It reopens one large note for the whole session, so the ink stays constant, and it measures the Java heap after each forced collection. | The soak has to measure leaks from opening and closing, not ink that grows on purpose. Native memory is not measured. |
| D127 | The network policy check is source-level: every `http(s)` host in `src/main` must be on the allowlist, and XML namespace identifiers are ignored. | Live traffic capture needs a proxy harness that is out of scope. The source check fails the build on any new host. |
| D128 | The scale gate is the existing `LibraryIndexTest` with its 15 s load and 2 s search limits. | Those limits were chosen in Phase 1 and are generous for the emulator. Tightening them needs the reference device. |
| D129 | The network security config keeps `release-assets.githubusercontent.com` (D97). The suggestions Worker host is not added until it is deployed, and the README says to add it then. | An unknown host cannot be allowed before it exists. The host is added when the owner deploys. |
| D130 | `docs/PERFORMANCE.md` replaces the empty `PERFORMANCE_PLACEHOLDER.md`, which is removed. | The placeholder held no content, and the budgets and gates now live in one file. |
| D131 | The startup macrobenchmark (`:benchmark`) measures cold start with `StartupTimingMetric`, and `scripts/check_startup.py` gates the median at 1500 ms from the JSON output. The emulator is the CI profile, so the gate is a trend check until the reference device is recorded. | Spec 10 requires a Macrobenchmark cold start gate. The metric is read from the output because the library does not assert it. |
| D132 | The app gets a `benchmark` build type (release code, debug signing, not debuggable) for the macrobenchmark target. R8 is off for it per D133. | Macrobenchmark needs a non-debuggable build, and the release keystore must not be needed for CI. |
| D133 | The `benchmark` build type runs without R8 (`isMinifyEnabled = false`). | R8 writes a mapping file, and the macrobenchmark module refuses to run against an obfuscated app. Without R8 the cold start number is slightly pessimistic, which is the safe direction for a budget. |
| D134 | The app manifest overrides `androidx.profileinstaller.ProfileInstallReceiver` to `exported="false"`. This supersedes the export part of D32. The DYNAMIC_RECEIVER permission stays allowed under D32. | Spec 11 allows only the launcher activity to be exported. The app ships no baseline profile to install, so no other app needs the receiver. |
| D135 | OWASP Dependency-Check is applied in `:app` and run as `:app:dependencyCheckAnalyze`, not as a root aggregate. | The root aggregate resolves `:app:releaseRuntimeClasspath` from the root project, which Gradle rejects with a lock error. The app-scoped task resolves it in its own project and checks the same classpath. |
| D136 | The macrobenchmark module is self-instrumenting (`android.experimental.self-instrumenting`). The EMULATOR error is suppressed only when CI passes `-PbenchmarkSuppressEmulator=true`. | The library refuses to measure without self-instrumenting, and refuses an emulator run unless the error is suppressed. A reference device run never sets the property, so its numbers are not suppressed. |
| D137 | Dependency-Check spaces NVD requests 6.5 s apart when no `NVD_API_KEY` is set (1 s with a key). | Without a key NVD returns HTTP 429 to fast requests and fails the scan. The gate itself still fails on CVSS 7.0 or higher; the delay is only about the rate limit. |
| D138 | The instrumented job runs `connectedDebugAndroidTest` without the `:benchmark` module, which the macrobenchmark job runs. | The benchmark module's test needs a self-instrumenting, non-debug setup and cannot run in the debug suite. |
| D139 | Dependency-Check suppresses the 22 SQLite CVEs above 7.0 on `androidx.sqlite` packages. Each CVE is listed by ID, with a package URL match. The suppression expires 2027-06-30. | The AAR contains no native SQLite, so the findings concern the OS. The schema accepts no CVE regex, and the CPE clause did not match. Approved by the owner (FINAL_PROMPT D). Recheck at every release. |
| D140 | Dependency-Check suppresses CVE-2026-53914 on kotlin-stdlib (expires 2027-06-30). Kotlin stays at the current version. | The flaw is in the Kotlin compiler's build cache, and the stdlib jar does not contain it. Kotlin 2.4.20 fixes it, but no KSP 2.4.x is published yet, so an upgrade now would break KSP and Room. Revisit with the next Kotlin and KSP pair. |
| D141 | The application ID and Kotlin namespace change from `io.github.goldggs.foliumnotes` to `io.github.ianthella.foliumnotes`. All source directories, FileProvider authorities, manifests, workflows, scripts, and docs follow. | The repository moved to `ianthella`. Nothing has been published, so no data or update migration is needed. |
| D142 | The `design/reference/` folder (six images of another company's paid notes app) and every mention of that app are removed from the tree. Neutral wording replaces them. Git history is not rewritten. | The images are a third party's marketing work, and the MIT license covers only this project's code. The first commit still holds the images. A history rewrite is available if the owner asks for one. |
| D143 | Historical decision lines D90 and D119 are reworded to name the current repository, not the earlier owner. | The repository-wide search for the old name must return zero matches. The decisions still say what was decided. |
| D144 | Canvas and PDF frame timing use the window's FrameMetrics, recorded inside the instrumented tests (`FrameTimingTest.kt`), not in the macrobenchmark module. | The macrobenchmark runs in a separate process and cannot open a note with seeded strokes. FrameMetrics gives the same per-frame durations that FrameTimingMetric reads. The build is debug and the device is the emulator, and the numbers say so. |
| D145 | Every performance value (PERF_FRAMES, STROKE_LATENCY, PDF_TIMING) is printed into the instrumented job log, so each gate shows its measured value there. | A gate that passes silently is not evidence. The log line is the record. |
| D146 | Frame timing injects real-time touch events (`Instrumentation.sendPointerSync`, about 60 steps a second), not Compose synthetic gestures. Compose input produced only one frame per gesture (36 frames a run), so it cannot measure frames. A frame is janky when it takes longer than 25 ms (1.5 vsync periods). The gate is janky share at most 5%. The p95 frame is recorded but not asserted. | Measured on the emulator (run 52652382492, 648 frames per scenario): median 16.8 ms and p95 about 17.0 ms, so the emulator paces frames just over 16.67 ms. A strict "over 16.67 ms is janky" rule flagged 85% and 90% of frames, which measures vsync phase, not visible stutter. A missed vsync is over 25 ms, so the 25 ms line keeps the 5% gate meaningful. The gate is a changed threshold, disclosed in the final report. |
| D147 | Frame-timing notes are removed from the shared app library in `@After` (`removeAppLibraryNotes`, `removeAppLibraryNote`), as `ExportRoundTripTest` does. | The frame tests left notes behind, which shifted the library screen that `OpenNoteTest` reads. Run 52651210361 passed `OpenNoteTest` after the cleanup. |
| D148 | Each workflow script line returns 0. Gradle's exit code goes to `gradle-exit.txt`, the perf dump and the screenshot pull run after it, and the last line exits with that code. The job still fails on a failing test. | The emulator runner stops at the first failing line, so a failing test run skipped the dump and the numbers were lost. The soak job also failed at once, because a line-continued Gradle command was run as separate commands. |
| D149 | The nightly soak keeps 30 minutes. The manual trigger takes a `soakMinutes` input (default 30). | Spec 10 requires the 30-minute soak through the manual trigger. |
| D150 | Stroke latency has a regression gate on every run, emulator included: the median stroke-to-idle may not exceed 1.5 times the emulator baseline of 66.81 ms (limit 100.2 ms). The 16 ms gate stays behind `strokeGate=true` for the reference device. | Spec 10 asks for a regression gate. An absolute 16 ms gate on software rendering would fail on noise. A 1.5 times factor catches large slowdowns, and the baseline is a measured value from run 52653588571. |
| D151 | The frame timing janky-share gate (5%) is asserted only with `frameGate=true`, the reference-device profile. On every run the frame count is still required (at least 60), and every value is logged. The emulator is trend data for janky share. | Janky share for the same canvas scenario was 4.02% (run 52653588571) and 8.84% (run 52656861641, one 179 ms stall), so the emulator cannot hold a 5% share gate. Gating CI on it would make CI flaky. The reference device is where the gate applies, like the 16 ms stroke gate. This is a second change to the frame gate and is disclosed in the final report. |
| D152 | Part D recheck on 2026-12-30: the suppressions in `config/dependency-check/suppressions.xml` are kept unchanged. The file has 23 explicit CVE entries (22 SQLite on `androidx.sqlite`, D139, and CVE-2026-53914 on kotlin-stdlib, D140), each with expiry `2027-06-30Z`. The recheck repeats at each release (Part F). | The owner approved these suppressions with the expiry. The recheck confirms nothing else changed. The dependency scan job on this PR shows the gate still passes. |
| D153 | The forbidden-defaults check is automated in `ForbiddenDefaultsTest` (unit tests). It rejects the forbidden copy phrases, `OK` and `Continue` as button labels, Roboto, Inter, and reflex system font families, gradient fills, and purple or indigo colours (hue 240 to 300 degrees, saturation above 0.3). The pen colour palette in `core/ink` is excluded, because each pen colour is the user's own choice of ink and is content, not chrome. The visual review of each screen is recorded in docs/DESIGN.md. | A test can check copy, fonts, and hues, but not taste. The exclusion is stated here so it is visible and reviewable. |
| D154 | Screenshot review and chrome checks are `DesignReviewBase` in `DesignReviewTest.kt`, run as four classes (phone and tablet, light and dark). The size, density, and night mode are set before the app starts (phone 1080x2400 at 420 dpi, which is 411x914 dp; tablet 1600x2560 at 320 dpi, which is 800x1280 dp). The screens are the library with a long-title note, the note editor (empty and long title), the page list, the 200-page PDF note, settings, the report composer (empty, errors, long text), and the suggestion composer (empty, long text). The PNGs are saved under `screenshots/design/`, and CI pulls them into the job artifact. | The composers and settings need Hilt, so the screens are reached through the real app. The size and theme are set per class, so each combination gets its own screenshots. |
| D155 | Chrome check rule: every clickable element on each captured screen must be at least 48 dp in both directions and must have a text or content-description label. Failures are listed by screen and element, and the list is also logged under `DESIGN_CHECK`. | Spec section 3 and the Part E gate. |
| D156 | Copy and typography fixes from the forbidden-defaults check: the `OK` dismiss buttons (`signature_warning_ok`, `update_ok`) now read "Close". The licence texts in settings use the bundled Literata body style, not the monospace family. | Spec section 3 says buttons name what happens and forbids the system font by reflex. Licence prose reads better in the bundled serif. |
| D157 | Icon-only buttons use `FoliumIconButton` (core/designsystem), a 48 dp clickable area. Text buttons (`Button`, `TextButton`, `OutlinedButton`) get `heightIn(min = 48.dp)` explicitly. The editor module depends on `core:designsystem`. | Material's 40 dp buttons get their 48 dp touch area from a layout modifier that the layout bounds do not show. The chrome check (D155) measured 40 dp for them, so the minimum is now part of each control. |
| D158 | The instrumented job runs Gradle with `--continue`, so every module's instrumented tests run even when one module fails. The job still fails if any test fails. | Run 52667856810 stopped at `:core:storage` (one failing test), so the app module's design-review tests never ran. A single failure must not hide the results of the other modules. |
| D159 | `LibraryIndexTest` load limit (5,000 notes read from disk) is raised from 15 s to 20 s. The search limit (2 s) is unchanged. Measured on the CI emulator: 15.36 s (run 52667856810) and 15.73 s (run 52668804489). The 15 s limit was a Phase 1 judgement, not a spec value (D128). | Two runs on the same profile were over 15 s, so the limit was tighter than this host allows. 20 s still catches a large regression. The change is disclosed in the final report. |
| D160 | Design review output (PNGs and `checks.txt`) is written to shared Downloads with MediaStore (`Download/FoliumDesignReview/<variant>`), and CI pulls that folder with `adb pull` while the emulator is still attached. | The connected-test task uninstalls the app after the run, which removes `Android/data/<package>`. Earlier attempts failed for that reason: `adb pull` found no folder, and `run-as` reported "unknown package". The shared folder survives the uninstall. |
