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

Status: provisional. The owner has not yet reviewed the screenshots. Run 52676152043 (head `52e14e3`) is the evidence.

- Screenshots: 44 PNGs (11 screens x phone and tablet x light and dark) and four `checks.txt` files. They are in the CI
  artifact `instrumented-test-results` under `FoliumDesignReview/`, not in the repository and not in the app (D160).
  The artifact is kept 14 days.
- Screens: library (long titles, many notes), note (long title), PDF note (200 pages), page list (empty and with
  pages), settings, report composer (empty, errors, long text), suggestion composer (empty, long text). Empty states are
  covered for note, page list, report, and suggestion.
- Touch targets and labels: every clickable element on every screen is 48 dp or larger in both directions and has a
  label. The 28 design-review cases passed, with 0 failures in each `checks.txt` (D155, D157).
- Forbidden defaults: `ForbiddenDefaultsTest` passed (D153). Visual review by the agent covered four screenshots
  (phone library, phone note, tablet report errors, phone settings). No forbidden default was seen in them. The
  owner should review the other 40.
- Known layout issues, not yet fixed: on the phone library the three bottom buttons wrap their labels onto two lines;
  on the phone note the colour row is partly below the fold.
- Copy and typography changes from the check are recorded as D156.
