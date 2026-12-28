# Architecture

## Modules

```
:app                 thin shell: Application, MainActivity, manifest, wiring
:feature:library     folders, notes, search, sort, import entry
:feature:editor      page canvas, pens, eraser, lasso, ruler, undo/redo
:feature:pdf         PDF import and annotation views
:feature:settings    preferences, about, licenses, export entry
:feature:update      update check and install flow
:feature:feedback    bug report composer and preview
:core:model          domain types, pure Kotlin, no Android
:core:data           repositories, the only data entry point for features
:core:storage        file format reader and writer, atomic writes, backup zip, Room index
:core:ink            stroke model, brush engine, geometry, hit testing
:core:pdf            PdfRenderer wrapper, render cache, flattened export
:core:navigation     route contracts shared by features
:core:designsystem   theme, tokens, typography, shared components
:core:common         result types (Outcome), logging wrapper, time and file helpers
:core:testing        fakes, test rules, golden data
build-logic          convention plugins (included build)
relay/               Cloudflare Worker for bug reports (TypeScript, not part of Gradle)
```

## Status

| Module | State |
|---|---|
| :app | Thin shell. Hosts the library and the editor. |
| :core:model | Folder, Note, NodeId, SortOrder, ConflictNames (tested). |
| :core:common | Outcome and FailureReason. |
| :core:designsystem | Theme, palette, Literata type scale, shapes, spacing, shared EmptyState. |
| :core:navigation | Route contract. |
| :feature:library | Folders, notes, search, sort, dialogs, and note open. |
| :feature:editor | Page canvas with pen, eraser, undo, and redo. Ink is in memory until page saving lands. |
| :core:ink | Stroke model, ink format version 1 codec, undo history, eraser hit test (tested). |
| All other modules | Empty skeletons with their convention plugins applied. |

## Rules enforced (spec 2.1)

- Features do not depend on each other. Cross-feature navigation goes through `:core:navigation`.
- Dependencies point inward: feature to core:data to core:storage to core:model.
- `:core:model` depends on nothing Android.
- Versions live only in `gradle/libs.versions.toml` (and the mirror in `build-logic`).

## Data flow

Repositories return `Flow<Outcome<T>>`. ViewModels expose an immutable state data class.
Events go up, state goes down. Long-running work uses structured coroutines, never `GlobalScope`.
