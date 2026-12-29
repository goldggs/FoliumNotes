# File formats

Status: the ink format version 1 reader and writer are implemented in `core:ink` (`InkCodec`) and tested
against the byte table below. The library layout and page files are in `core:storage` (`LibraryCodec`, `PageCodec`).
The backup format is in `core:backup`. Each section below names the code that reads or writes it.

## Library layout (app-private storage, spec 7.1)

```
library/
  format.json                  {"format":"foliumnotes-library","version":1}
  folders/<id>/folder.json     folder record
  notes/<id>/note.json         note record
  notes/<id>/pages/<n>.json    page record (template)
  notes/<id>/ink/<n>.bin       strokes for page n (see the ink format)
  notes/<id>/pdf/source.pdf    copy of the imported PDF (PDF notes only)
```

`format.json` is written by `encodeFormat` (`LibraryCodec`). Folder and note records are written by `encodeFolder` and
`encodeNote`. Both have these fields, in this order:

- `folder.json`: `version` (1), `id`, `parentId` (folder ID or null for the library root), `name`, `created`, `modified`
  (milliseconds since the epoch).
- `note.json`: `version` (1), `id`, `folderId` (folder ID or null for the library root), `title`, `kind` (`HANDWRITTEN`
  or `PDF`), `created`, `modified`.

`pages/<n>.json` is written by `encodePageMeta` (`PageCodec`): `{"format":"foliumnotes-page","version":1,"template":"lined"}`.
It holds the template only. The paper colour is not stored, and a PDF page has no reference in its page file: the PDF
is the note's `pdf/source.pdf`.

- IDs are random UUIDs (`LibraryStore`). Never derived from names.
- Every JSON file has a `version` field.
- Readers reject unknown major versions with a clear message and never delete the file.
- Writes are atomic: a temp file in the same directory, then an atomic move (`AtomicFile`).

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

## Backup format `.fnbackup` (spec 7.3), version 1

A zip archive (`BackupWriter`, `BackupReader`). The payload entries use the library layout above, with paths relative to
the archive root. The archive also holds `backup.json`, which is the manifest:

```
{"format":"foliumnotes-backup","version":1,"appVersion":"...","createdAt":"...",
 "entries":[{"path":"notes/<id>/note.json","size":123,"sha256":"<64 lowercase hex>"}, ...]}
```

- `format` is the constant `foliumnotes-backup`. `version` is 1. `appVersion` is the app version that wrote the file.
  `createdAt` is an ISO-8601 time.
- `entries` lists every payload entry and no other. Its paths must match the archive's files exactly. `size` is the
  uncompressed byte count and `sha256` is the SHA-256 of the uncompressed bytes.
- The manifest itself is not listed in `entries`.

Import checks run in this order (`BackupReader`). The first failing check decides the result, and nothing is written:

1. Entry path safety for each entry, while reading. The path must not be empty, must not start with `/`, must not
   contain a backslash or a colon, and must not have an empty, `.` or `..` segment. A failure is `ZIP_SLIP`.
2. The same entry name appearing twice is `NOT_A_BACKUP`.
3. Entry count, up to 20,000. More is `TOO_MANY_ENTRIES`.
4. Entry size, up to 64 MiB uncompressed. Reading stops as soon as the limit is passed, so a zip bomb does not fill
   memory. A failure is `TOO_LARGE`.
5. Total size, up to 512 MiB uncompressed. A failure is `TOO_LARGE`.
6. An archive with no entries, or bytes that are not a zip, is `NOT_A_BACKUP`.
7. `backup.json` present (`MANIFEST_MISSING` if not).
8. `backup.json` decodes as the manifest (`MANIFEST_INVALID` if not). A path listed twice is also `MANIFEST_INVALID`.
9. `format` is `foliumnotes-backup` (`NOT_A_BACKUP` if not).
10. `version` is 1. A higher version is `UNSUPPORTED_VERSION`.
11. The listed paths equal the archive's payload files (`FILE_SET_MISMATCH`).
12. Each file's size and SHA-256 match its entry (`HASH_MISMATCH`).

After the reader accepts the archive, `LibraryImport.planImport` checks the layout (`NOT_A_LIBRARY`). The layout is
refused when any of these holds:

- a file lies outside the layout, or a directory name is not an ID of letters, digits and dashes (1 to 64 characters);
- a `folder.json` or `note.json` cannot be parsed, has no `version`, or has a `version` above 1;
- a note's `folderId`, or a folder's `parentId`, names a folder that is not in the archive;
- folder parents form a cycle, including a folder that is its own parent;
- a page or ink file belongs to a note that is not in the archive, or has a name other than `pages/<n>.json`,
  `ink/<n>.bin` or `pdf/source.pdf`.

Refusals name one problem each. The user sees one plain sentence for each `BackupProblem`.

Subtree export (`LibraryExport.collect` with a folder ID) writes the root folder with `parentId` set to null, because
its parent is not in the archive. A whole-library export keeps every `parentId` and `folderId`.

Import re-keys the archive (`LibraryImport.planImport`). Every folder and note gets a new ID, and every `parentId` and
`folderId` is remapped to the new ID. A null reference moves to a new wrapper folder, which holds the top-level items
of the archive and sits inside the chosen target folder. The wrapper's name is the file name without `.fnbackup`, made
unique with `ConflictNames`. No old ID appears in the imported files.

Limits: 64 MiB per entry, 512 MiB total, 20,000 entries (`BackupLimits.DEFAULT`).

Publishing (`BackupStaging`, and `LibraryStore.restoreBackup` in `core:storage`) writes into a staging folder and renames
it into place in one step. An existing target is never overwritten.

Tests: `BackupTest` (archive format and reader checks), `LibraryImportTest` (subtree export, re-keying, and each layout
refusal), `RestoreBackupTest` (instrumented: byte-exact restore under new IDs, name numbering, refusal changes nothing,
interrupted restore changes nothing).
