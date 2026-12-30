# Status

Phase: FINAL_PROMPT Part E (design pass) merged. Part F (tag v1.0.0) next.

- Part A (rename): PR #29, merged as `f035058`.
- Part B (brand removal): PR #29, merged as `f035058`.
- Part C (performance): PR #30, merged as `08379f0`. Gates in docs/PERFORMANCE.md, D151.
- Part D (suppressions): PR #31, merged as `8f68249`. D152.
- Part E (design pass): PR #32, merged as `41e494c` (squash of head `f4c5c3f`, CI run 52677718785 green on all five jobs).
  - 28 design-review cases passed on run 52676152043 (head `52e14e3`); 44 screenshots and 4 `checks.txt` in the artifact.
  - Touch targets: 0 failures in `checks.txt`. Forbidden-defaults unit test passed.
  - Design is provisional (docs/DESIGN.md). Owner has not reviewed the screenshots.
  - Decisions: D153 to D160. D158 (`--continue`), D159 (library load limit 15 s to 20 s), D160 (screenshots via shared Downloads).

Done in Part E: design review tests, FoliumIconButton, 48 dp text buttons and drag handle, report error state, copy fixes, screenshot capture and CI copy, DESIGN.md results.

Left:
1. Part F: confirm the `main` CI run for `41e494c` is green. Then tag `v1.0.0` on `main` only.
2. Verify release assets (`FoliumNotes.apk`, `version.json`), APK SHA-256 against `version.json`, and `apksigner` certificate against `RELEASE_CERT_SHA256`. Record in docs/RELEASING.md.
3. Final report (five sections, including Owner steps after release).

Known open items:
- `check_apk.sh` allow-list includes `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Spec allows only INTERNET and REQUEST_INSTALL_PACKAGES. Not resolved.
- Design review layout issues (docs/DESIGN.md): library bottom buttons wrap; note colour row partly below the fold.
- Owner review of 40 of 44 screenshots (agent reviewed 4).
- Old images remain in the first commit's history. A rewrite is available if the owner asks.

Next exact step: `gh`-style check of the `main` CI run for `41e494c` (`python3 /home/user/.tools/waitrun.py main`), then Part F.
