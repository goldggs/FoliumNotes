# Performance

Status: targets, with the Phase 3 render timing measured on the CI emulator. Other rows are not measured yet. The CI emulator is not the reference device, so its figures are a regression signal, not a device claim.

## Reference device

Not chosen yet. The spec asks for a mid-range tablet from about 2021. The owner should name the
exact model before measurements are recorded here.

## Targets (spec 10)

| Metric | Target | Gate | Measured |
|---|---|---|---|
| Cold start to interactive library | 1.5 s or less | Macrobenchmark in CI | Not yet (no benchmark module) |
| Stroke latency, pen tip to pixel | 16 ms or less | Test harness, regression fails CI | Not yet |
| Canvas frame rate during pan and zoom | 60 fps, 120 fps where supported | Macrobenchmark frame timing | Not yet |
| PDF pan and zoom, 200-page PDF | 60 fps, no jank | Macrobenchmark on fixture | Not yet (no benchmark module) |
| PDF render time, 200-page fixture (Phase 3 gate) | Median under 150 ms, p95 under 400 ms, cache within 64 MiB | `PdfFixtureTest`, pages rendered in order | Median 4 ms, p95 12 ms, max 27 ms (CI emulator, run `52520549727`) |
| Memory, large open note | 200 MB steady, no growth over 30 min | Scripted soak test | Not yet |
| Library scale | 5,000 notes listed and searched | Generated fixture, timed test | Not yet |
| Release APK size (arm64, R8) | 25 MB or less | Size check in CI | Not yet (no release build yet) |
| Battery | No wake locks, no background work | Lint rule and manifest check | Manifest has no services or wake locks |

## Battery notes

- The manifest declares no services, receivers for background work, or wake lock permissions.
- The update check runs once per app launch and never in the background.
