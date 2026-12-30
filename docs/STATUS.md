# Status

Phase: FINAL_PROMPT Part F (tag v1.0.0). Blocked on one owner input. Parts A to E are merged.

- Part A (rename): PR #29, `f035058`.
- Part B (brand removal): PR #29, `f035058`.
- Part C (performance): PR #30, `08379f0`. D151.
- Part D (suppressions): PR #31, `8f68249`. D152.
- Part E (design pass): PR #32, `41e494c` (head `f4c5c3f`, CI 52677718785 green). D153 to D160.
- `main` head: `c36ed56` (STATUS update on top of `41e494c`). CI run 52679000569 green.
- Tag `v1.0.0` pushed on `c36ed56`.
- Release run 52680210877 FAILED: repository variable `RELEASE_CERT_SHA256` is not set. Tag, version code, and keystore secret checks passed.

Left:
1. Owner: set repository variable `RELEASE_CERT_SHA256` (SHA-256 of the release certificate). See docs/RELEASING.md.
2. Re-run release `v1.0.0` (or re-push the tag). Then verify: `FoliumNotes.apk` SHA-256 equals `apkSha256` in `version.json`; `apksigner verify --print-certs` matches `RELEASE_CERT_SHA256`. Record in docs/RELEASING.md.
3. Final report (five sections, including Owner steps after release).

Open items:
- `check_apk.sh` allow-list includes `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Spec allows only INTERNET and REQUEST_INSTALL_PACKAGES. Not resolved.
- Design review layout (docs/DESIGN.md): library bottom buttons wrap; note colour row partly below the fold.
- Owner review of 40 of 44 screenshots (CI artifact `instrumented-test-results`, run 52676152043, kept 14 days).
- Old images remain in the first commit's history. A rewrite is available if the owner asks.
- Owner steps after release: see the final report.

Next exact step: the owner sets `RELEASE_CERT_SHA256`, then re-run release `v1.0.0`.
