# Design

Status: provisional (Phase 9 review below). The reference screenshots in `design/reference/` are TouchNotes marketing images,
not app UI. They show feature highlights, not screen layouts, so the layout rules below are derived
from the spec and the three visible UI cues (top toolbar, side pen toolbar, canvas). Mark any screen
that changes once real TouchNotes UI is supplied.

## One sentence per screen

- **Library**: a student opens it to find or start a note in a folder.
- **Editor (canvas)**: a student opens a note to write or draw with a stylus.
- **PDF page view**: a student opens an imported PDF to annotate it.
- **Settings**: a student changes theme, pen defaults, and ruler units, or exports their data.
- **Update prompt**: a student is told a newer build exists and chooses to install or not.
- **Bug report composer**: a student reviews exactly what will be posted publicly and sends it or cancels.

## Palette (5 colors, each with one job)

| Name | Light | Dark | Job |
|---|---|---|---|
| Paper | #F7F5EF | #0E0F0D | Page and app background |
| Ink | #1B1F1C | #E8E6DE | Body text and default pen |
| Folium green | #2F6B4F | #7FC4A0 | The single accent, primary actions only |
| Rule | #D9D6CC | #2A2E2B | Dividers, template lines |
| Error | #A33A2E | #F08A7E | Errors. Always paired with text or an icon |

Dark theme is near-black (#0E0F0D), not gray-900. The system theme is followed by default.

## Typography

- One typeface: **Literata** (SIL Open Font License), bundled in `core/designsystem/src/main/res/font/`.
- Reason: a reading serif designed for long text, which suits notes. Not Inter, Roboto, or the system font.
- Type scale (named roles, sp units so system font scale applies): headlineMedium 28, titleLarge 22,
  titleMedium 17, bodyLarge 16, bodyMedium 14, labelLarge 14.

## Spacing, radius, elevation

- Spacing on a 4 dp grid: xs 4, sm 8, md 16, lg 24, xl 32. Minimum touch target 48 dp.
- Corner radius: 4 dp (small controls), 8 dp (buttons and fields), 16 dp (sheets and dialogs).
- Elevation: none on lists and cards. A shadow appears only on things that float above the page
  (menus, the pen toolbar, dialogs).

## The one product detail

The pen toolbar and the ruler belong to the page, not to a menu. The ruler is part of the view and
is never exported unless the user chooses it. Strokes snap to the ruler edge while it is visible.

## Components (one set, used everywhere)

Buttons, menus, dialogs, toolbars, list rows, and the empty state are shared from `core/designsystem`.
The empty state always has one sentence of what to do, then the actions. Example: "Your library is
empty. Create a folder or import a PDF to start." with "New folder" and "Import PDF".

## Copy rules

Short, literal, states what happens. Buttons name the action ("Export PDF", "Delete 3 pages"), never
"OK" or "Continue". No greetings, no celebration, no personality copy.

## Motion

Motion only in response to a user action, and only to show what changed. Reduce-motion is honored.
No animation runs off-screen.

## Phase 9 review (checked against the code)

Reference check: the six images in `design/reference/` were re-checked and are TouchNotes marketing images
(headline graphics, feature collages, and one purple and blue palette). None shows an app screen, so no screen can be
matched to them. The UI stays provisional, and the layout rules above remain the basis. Deliberate differences from
the reference: the palette is paper, ink, and folium green, not purple, and the typeface is Literata, not handwriting.

Verified in code:
- Palette: the five colors in `core/designsystem` match the table above in light and dark.
- Typography: Literata is the only bundled typeface (`res/font/literata_regular.ttf`). No Inter, Roboto, or
  system-default font family is referenced in Kotlin.
- Empty state: library and editor. Error state: library (`LibraryState.Error`). Loading state: library and editor.

Not verified yet (open for Phase 9):
- Long-content states on every screen (long titles, many notes, long folder names).
- Screenshot tests for the main screens at phone and tablet sizes in both themes. The only captured images today are
  editor ink canvas snapshots from `EditorReviewTest`, uploaded by CI as review artifacts.
- Forbidden-default layout review of each screen (cards inside cards, centered hero, and similar).
