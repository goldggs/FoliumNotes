# Roadmap

## Out of scope for v1 (spec section 4.2)

These items are recorded here and deliberately not built in v1.

- Text boxes, shapes beyond straight line, mind maps, flashcards.
- Web clipping, video import, PPT, Word, EPUB import.
- Cloud sync, WebDAV, Dropbox, any account system.
- Any AI feature.
- Handwriting-to-text, formula recognition, audio recording.
- Tablet multi-window split-screen optimization beyond not crashing.
- Phone-specific layouts (the target is tablets; phones must work but are not optimized).

## Build gates still to add before v1.0.0 is considered done

- OWASP Dependency-Check in CI (spec 10, 11).
- SBOM generation attached to releases (spec 14).
- Macrobenchmark modules for cold start and canvas frame timing (spec 10).
- Stroke latency harness (spec 10).
- Scripted soak test for memory (spec 10).
- Library scale test with 5,000 generated notes (spec 10, 15).
- APK size gate at 25 MB (spec 10).
- Manifest and battery lint rule (spec 10).
- Signature check at startup (spec 11).

## Feature work still to build

See the final report for the current state of each feature area.
