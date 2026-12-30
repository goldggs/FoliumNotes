# Status

Phase: FINAL_PROMPT Parts A to F complete. Release v1.0.0 published.

- Part A (rename): PR #29, `f035058`.
- Part B (brand removal): PR #29, `f035058`.
- Part C (performance): PR #30, `08379f0`. D151.
- Part D (suppressions): PR #31, `8f68249`. D152.
- Part E (design pass): PR #32, `41e494c`. D153 to D160. Design is provisional (docs/DESIGN.md).
- Part F (release): PR #33 (`d49b058`, D161 permission allow-list) and PR #34 (`38dda39`, digest parser, D161). Tag `v1.0.0` on `38dda39`. Release run `52728425658` succeeded.
- `main` head at last update: see `git log`. The docs commits after `38dda39` do not change the release.

Release v1.0.0 verified (docs/RELEASING.md has the outputs):
- `FoliumNotes.apk` SHA-256 `b160307896e79eab26e836b44b5602f161187ce5116fed52a7f1fd9304c41f2c` equals `apkSha256` in `version.json`.
- Signer certificate SHA-256 `46fbc1c3bbcedbe0be7df8116b2f1af4cdc323946dc358edd6fe4d96f81e7dd9`. Release step 12 compared it with `RELEASE_CERT_SHA256` (normalized) and passed.
- README link returns HTTP 200 with the APK and the same SHA-256.
- Release assets: exactly `FoliumNotes.apk`, `version.json`, `FoliumNotes.sbom.json`, `mapping.txt`.

Left (owner steps, not blocking the release):
1. Check `RELEASE_CERT_SHA256` against `keytool -list -v` on the keystore.
2. Deploy the bug relay and suggestions Worker.
3. Enable Discussions and create the "Ideas" category.
4. Send the GraphQL repository and category IDs.
5. Record the reference device profile in docs/PERFORMANCE.md.
6. Optionally add `NVD_API_KEY`.
7. Rotate the GitHub token (new token, Worker secret, revoke old).
8. Test the download on a friend's tablet.

Open items:
- Design review layout (docs/DESIGN.md): library bottom buttons wrap; note colour row partly below the fold.
- Owner review of 40 of 44 screenshots (CI artifact `instrumented-test-results`, run 52676152043, kept 14 days).
- Old images remain in the first commit's history. A rewrite is available if the owner asks.
- Apksigner was not available in the sandbox. Certificate printing used the apksig 9.5.3 library. CI's apksigner step printed the same digest.

Next exact step: none in the repository. The owner steps above.
