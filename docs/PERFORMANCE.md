# Performance and quality gates

Budgets come from spec section 10. Each row names the gate that enforces it and where that gate runs.

## Device profile

- **Reference device (spec target):** a mid-range tablet from about 2021. Owner to record the exact model here
  before the 16 ms stroke gate is switched on. Until then no reference-device run exists.
- **CI emulator (what the PR jobs use):** Android 14 (API 34), `google_apis` x86_64, GitHub-hosted runner, software
  rendering. Numbers from this profile are logged and show regressions in trend only. They are not the spec target.

## Budgets and gates

| Metric | Target | Gate | Where it runs | Status |
| --- | --- | --- | --- | --- |
| Cold start to interactive library | 1.5 s or less | Macrobenchmark `StartupBenchmark` (`:benchmark`), median of `timeToInitialDisplayMs`, via `scripts/check_startup.py` | Macrobenchmark CI job (emulator, trend only) | Enforced on the emulator. Last green run: median 674 ms (run 52629618253). Reference device pending. |
| Stroke latency, input to idle | 16 ms or less | `StrokeLatencyTest`. Logged on every run. Gated only with `strokeGate=true`. | Instrumented job (logs); reference device (gate) | Logged; gate waits for the reference device |
| Canvas frame rate during pan and zoom | 60 fps | Macrobenchmark frame timing | Not yet added (see Open items) | Open |
| PDF pan and zoom, 200-page PDF | 60 fps, no jank | Macrobenchmark on `pages200.pdf` | Not yet added (see Open items) | Open |
| Memory, large open note | 200 MB or less, no growth over 30 minutes | `MemorySoakTest` (Java heap, sampled every 10 cycles) | Nightly `soak.yml` only | Wired; first nightly run pending |
| Library scale | 5,000 notes listed and searched | `LibraryIndexTest.fiveThousandNotesListAndSearchThroughTheIndex` (load under 15 s, search under 2 s) | Instrumented job | Passing in CI |
| Release APK size | 25 MB or less | `scripts/check_apk.sh` | CI build job and release workflow | Enforced |
| Battery: no wake locks, no background work | None | `PolicyScanTest.noBackgroundWorkIsScheduled`, manifest check in `check_apk.sh` | Unit tests and CI build job | Enforced |

## Other quality gates

| Gate | Where | Notes |
| --- | --- | --- |
| ktlint, detekt, Android Lint (warnings as errors) | CI build job | Lint runs on the debug variant. |
| Unit tests | CI build job | Includes `PolicyScanTest` and `SignatureCheckTest`. |
| Instrumented tests | CI instrumented job | Emulator API 34. |
| Permissions, exported components, `allowBackup`, debuggable | `scripts/check_apk.sh` | Exported components must be the launcher activity only. |
| Network hosts | `PolicyScanTest.everyHostInTheSourceIsAllowed` and `networkSecurityConfigListsTheAllowedHostsAndDeniesCleartext` | Source-level check, not a live traffic capture. |
| Dependency vulnerabilities (CVSS 7.0 or higher fails) | CI dependency-scan job, `:app:dependencyCheckAnalyze` (release runtime classpath) | Reviewed suppressions in `config/dependency-check/suppressions.xml` (D139, D140), each expires 2027-06-30. Set the optional `NVD_API_KEY` secret: without it, requests are spaced out (D137) and the first run takes about 25 minutes. |
| SBOM | CI dependency-scan job (artifact) and release workflow (release asset) | CycloneDX JSON, `FoliumNotes.sbom.json`. |
| Signing certificate matches the release certificate | Release workflow, and the startup check in the app | Debug builds skip the check. Offline use is never blocked. |

## Thresholds not in the spec

- Library scale: the 15 s load and 2 s search limits are judgment calls for the emulator profile. They are generous on
  purpose, so they catch large regressions and not noise (see `docs/DECISIONS.md`).
- Memory growth: 20 MB of Java heap growth after the first sample. The 200 MB ceiling is the spec value.

## Open items

- Canvas frame timing and PDF frame timing (60 fps pan and zoom, 200-page PDF). The `:benchmark` module has startup only.
- Reference device recorded here, and `strokeGate=true` enabled for that device. Owner step: the device must be physically available.
- First nightly soak run recorded, with its numbers, in `docs/STATUS.md`.
- Emulator startup numbers are a trend gate only. They are not the spec's reference-device figure.
