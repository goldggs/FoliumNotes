# File formats

Status: the ink format version 1 reader and writer are implemented in `core:ink` (`InkCodec`) and tested
against the byte table below. The library layout, the page files, and the backup format are not implemented yet.

## Library layout (app-private storage, spec 7.1)

```
library/
  format.json                  { "format": "foliumnotes-library", "version": 1 }
  folders/<id>/folder.json
  notes/<id>/note.json         title, created, modified, template defaults
  notes/<id>/pages/<n>.json    page metadata, template, paper color, pdf reference
  notes/<id>/ink/<n>.bin       strokes for page n (versioned binary)
  notes/<id>/pdf/source.pdf    copy of imported PDF, if any
```

- IDs are random UUIDs. Never derived from names.
- Every JSON file has a `version` field.
- Readers reject unknown major versions with a clear message and never delete the file.
- Writes are atomic: temp file in the same directory, flush, rename.

## Ink format `.bin` (spec 7.2), version 1

Little-endian. Planned byte layout:

| Offset | Size | Field |
|---|---|---|
| 0 | 4 | Magic `FNIK` (0x46 0x4E 0x49 0x4B) |
| 4 | 2 | Format version (uint16), currently 1 |
| 6 | 4 | Stroke count (uint32) |
| 10 | variable | Strokes, repeated |

Each stroke:

| Size | Field |
|---|---|
| 2 | Pen type ID (uint16). Unknown IDs load as ballpoint and keep their data. Known IDs: 1 = ballpoint. |
| 4 | Color ARGB (uint32) |
| 4 | Width (float32) |
| 4 | Point count (uint32) |
| 20 per point | x (f32), y (f32), pressure (f32), timestamp (uint64 ms) |

## Backup `.fnbackup` (spec 7.3)

A zip containing the library subtree plus `backup.json`:

```
backup.json   { "format": "foliumnotes-backup", "version": 1, "appVersion": "...",
                "createdAt": "...", "manifest": { "<entry path>": "<sha256 hex>" } }
```

Import rules: validate the manifest before writing; reject absolute paths and `..` segments;
reject entries whose uncompressed size exceeds the documented limit; cap total uncompressed size;
write to a staging folder first and move into place only after full validation.

Limits (to be set with the implementation and recorded here): maximum single entry size and maximum
total uncompressed size. Values are not yet fixed.
