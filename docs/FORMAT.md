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

One file per page: `notes/<note id>/ink/<page number>.bin`. A page with no file is blank. Little-endian throughout.
The file is written atomically (temp file, flush, rename), so a crash leaves the old file or the new one, never half.

Header:

| Offset | Size | Field |
|---|---|---|
| 0 | 4 | Magic `FNIK` (0x46 0x4E 0x49 0x4B) |
| 4 | 2 | Format version (uint16), currently 1. A higher version is refused and the file is kept. |
| 6 | 4 | Stroke count (uint32) |
| 10 | variable | Strokes, one after another |

Each stroke:

| Size | Field |
|---|---|
| 2 | Pen type ID (uint16). See the pen table below. An unknown ID is kept as stored and drawn as a ballpoint. |
| 4 | Colour ARGB (uint32) |
| 4 | Base width (float32), in page units |
| 4 | Point count (uint32) |
| 20 per point | x (float32), y (float32), pressure (float32, 0 to 1), timestamp (uint64, milliseconds since the stroke began) |

Coordinates are in page units: a page is 1000 units wide (the width of A4, 210 mm) and 1414 units high, so one
millimetre is `1000 / 210` units. Zoom never changes stored coordinates.

A file that is cut short, has trailing bytes, or has a point count larger than the file is unreadable. The editor
shows the note as unreadable and never overwrites the file.

Pen table (IDs are part of the format and never change). Width steps are base widths in page units, finest first:

| ID | Pen | Width steps | Pressure response | Notes |
|---|---|---|---|---|
| 1 | Ballpoint | 2, 3, 4, 6, 8 | slight | |
| 2 | Fountain | 3, 5, 7, 9, 12 | strong | tapers at both ends |
| 3 | Pencil | 2, 3, 4, 6, 8 | slight | 55 % opacity |
| 4 | Marker | 8, 12, 16, 20, 26 | none | square tip |
| 5 | Highlighter | 14, 18, 24, 30, 38 | none | 35 % opacity, multiply blend, drawn beneath ink |
| 6 | Brush | 4, 7, 10, 14, 18 | strong, smoothed | |

The stored pressure is always the pressure the stylus reported. The global pressure setting only changes how it is
drawn, so turning it off loses nothing.

## Page file `notes/<note id>/pages/<page number>.json`

```json
{"format":"foliumnotes-page","version":1,"template":"lined"}
```

`template` is one of `blank`, `lined`, `grid`, `dotted`. An unknown template reads as `blank`. Page numbers start at 1
and have no gaps. The page count is read from these files and copied to the library index.

Page operations are one rename per file, into a slot that is free at that moment:

- Delete removes the page and shifts later pages down. A note always keeps at least one page.
- Duplicate shifts later pages up and copies the page and its ink into the next slot.
- Move takes the page out to a spare slot, shifts the pages between, and places it at the new position.

A crash between two renames can leave the pages after the cut hidden until the next successful edit. Nothing is
deleted by these operations except the page that was asked to be deleted.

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

## Backup format `.fnbackup` (spec 7.3), version 1

A zip archive. The payload entries use the library layout above (paths relative to the archive root). The
archive also holds `backup.json`:

```
{ "format": "foliumnotes-backup", "version": 1, "appVersion": "...", "createdAt": "...",
  "entries": [ { "path": "notes/<id>/note.json", "size": 123, "sha256": "<64 lowercase hex>" }, ... ] }
```

- The manifest lists every payload entry and no others. Its file set must match the archive exactly.
- Import checks, in order: entry paths (no absolute path, no `..`, `.` or empty segment, no backslash, no colon),
  entry size limit and total size limit (zip bomb protection, read in bounded chunks), entry count, manifest present
  and parseable, format name, version (a higher version is refused), file set, then each file's size and SHA-256.
- The first failing check decides the result and nothing is written. Refusals name one problem: not a backup,
  zip slip, too large, too many entries, manifest missing or invalid, unsupported version, file set mismatch, or
  checksum mismatch.
- Default limits: 64 MiB per entry, 512 MiB total, 20,000 entries.
- Publishing writes into a staging folder and renames it into place in one step. An existing target is never
  overwritten.

Implemented in `core:backup` (`BackupWriter`, `BackupReader`, `BackupStaging`), tested by `BackupTest`.
