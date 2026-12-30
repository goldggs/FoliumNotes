# FoliumNotes

FoliumNotes is a free, open-source, offline notes and drawing app for Android stylus tablets.
Folders, handwritten pages, PDF annotation, and your own files, with no account and no cloud.

License: MIT (see [LICENSE](LICENSE)).

## Download

[Download FoliumNotes.apk](https://github.com/ianthella/FoliumNotes/releases/latest/download/FoliumNotes.apk)

This link works once the first release (v1.0.0) is published.

## Install on your tablet

1. Tap the download link above on the tablet.
2. When the browser asks, allow installs from this browser. Tap Settings, turn on the switch, then go back.
3. Open the downloaded FoliumNotes file and tap Install.

FoliumNotes checks for updates when you open it. Updates are offered inside the app, and Android asks
you to confirm each install.

## Build from source (developers)

Requirements: JDK 21, Android SDK with platform 37.1 and build-tools 37.0.0, Node 22 for the relay tests.

```
./gradlew ktlintCheck detekt test lintDebug    # static checks and unit tests
./gradlew :app:assembleDebug                   # debug APK
./gradlew connectedDebugAndroidTest            # instrumented tests (needs an emulator or device)
```

Release builds need the signing secrets described in [docs/RELEASING.md](docs/RELEASING.md).
Without them, `:app:assembleRelease` produces an unsigned APK.

The bug report relay lives in [relay/](relay/). See [relay/README.md](relay/README.md).

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Design](docs/DESIGN.md)
- [File formats](docs/FORMAT.md)
- [Threat model](docs/THREAT_MODEL.md)
- [Performance](docs/PERFORMANCE.md)
- [Releasing](docs/RELEASING.md)
- [Decisions](docs/DECISIONS.md)
- [Roadmap](docs/ROADMAP.md)

## Reporting a problem

Open FoliumNotes, go to Settings, and tap Report a problem. You see the exact text before anything is sent,
and nothing is sent until you tap Send report. Reports are posted publicly on GitHub.
If sending fails, you can share the same text as a file instead.

## Privacy

No analytics, no telemetry, no crash-reporting service, no advertising. The app contacts the network only
for the update check and for a bug report you choose to send.
