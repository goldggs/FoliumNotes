# Design

Status: provisional. The UI is built from the rules below and from the owner's written notes. No reference screenshots
are kept in the repository. Every screen is provisional until the owner reviews it on a device. Layout changes are
recorded here with their reason.

The screenshots of each main screen are in CI artifacts (`screenshots/design/`) at phone and tablet sizes, in both
themes. They are reviewed by eye and are not in the repository (D154).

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

## Part E review results

Run and head are recorded in docs/STATUS.md. Checks are automated where a test can judge them.

- Forbidden-defaults check: `ForbiddenDefaultsTest` (unit tests), D153. Visual review: the owner reviews each screenshot.
- Touch targets and labels: `DesignReviewBase.checkChrome` on every captured screen, D155. Each result is logged under
  `DESIGN_CHECK`, with the per-screen totals in `checks.txt` next to the screenshots.
- Copy and typography changes from the check are recorded as D156.
