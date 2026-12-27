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

## Gaps found during the build (not yet resolved)

| # | Gap | Plan |
|---|---|---|
| D27 | No Android SDK-backed CI run has been verified yet at the time of this commit. | See the final report. |
| D29 | Lint check GradleDependency is disabled | It reports any dependency that is not the newest release, which would block every build on version age. Dependabot opens update pull requests weekly instead (spec 11). Other lint checks stay errors. |
| D28 | OWASP Dependency-Check, SBOM generation, and Macrobenchmark are not yet configured. | Tracked in ROADMAP.md under "Build gates still to add". |
