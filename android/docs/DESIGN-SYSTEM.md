# Design system

The tokens live in `app/src/main/java/com/elgansayer/shimasanpo/ui/theme/Theme.kt`. `ThemeContrastTest`
checks the floors below in every theme, `DesignRulesTest` checks the source for the rules marked
**(tested)**, and `AccessibilityTest` checks the screens on a device. A change that breaks one fails
`make test` or `make test-device`.

The app is built for learners with low vision: high contrast, large text, clear edges. The palette
is "Matcha": soft green-tinted neutrals with a green primary, and one colour per level so the eye
can find things by colour as well as by text.

## Colour

Use `Ri.c.<token>`. Never write a colour literal in a screen **(tested)**.

| Token | Use |
|---|---|
| `bg` | Screen background |
| `surface1` | Cards, navigation bar |
| `surface2` | Inputs, selected options, areas nested in a card |
| `surface3` | Pressed states, segmented-control tracks |
| `borderSubtle` | Card edges and dividers. Decorative only |
| `borderStrong` | Edges of controls: inputs, secondary buttons, unselected options (3:1 or more) |
| `textPrimary`, `textSecondary` | The only two text colours, both 6:1 or more on every surface |
| `primary` / `onPrimary` | One filled button per area, selection, progress |
| `primaryContainer` / `onPrimaryContainer` | Tonal buttons and selected options |
| `info`, `warning`, `danger` / `onDanger` | Status only |
| `reading` | Kana readings next to the Japanese they read (6:1 or more on every surface) |
| `green`, `blue`, `violet`, `amber`, `pink` | Accent pairs (`fg` ink, `container` fill) for levels and feature icons |

`Ri.c.level(level)` gives a level's accent: N5 green, N4 blue, N3 violet, N2 amber, personal
islands ("mine") pink. Use it for level tags (`LevelTag`), level progress meters and level choice
tiles (Course journey, Exam centre: the chosen tile is filled with its level's `container`).
Every accent `fg` reads at 4.5:1 or more on every surface and on its own `container`.
Colour never carries meaning alone: a level tag always shows the level name.

There is no fainter text colour; do not dim text with alpha, except for disabled controls.

## Type

Material slots, never `fontSize` literals **(tested)**. UI text is 13sp or more, and reading text 14sp or more.
Sizes below are at the default size of all text.

Settings > Text and size has an "All text" slider (85 to 200%, the native `textScale` preference).
It scales every Material slot and all Japanese text, on top of Android's own font size. The separate
sizes of Japanese, readings, romaji and English set how large each is next to the rest. For layout decisions that depend on
text size (segmented controls, stacked buttons), read `Ri.fontScale`, which combines both; never
read `LocalDensity.current.fontScale` directly.

| Slot | sp / line | Use |
|---|---|---|
| `headlineMedium` | 24 / 32 | One screen title |
| `headlineSmall` | 20 / 28 | Large section or hero titles |
| `titleLarge` | 18 / 26 | Card and section titles |
| `titleMedium`, `titleSmall` | 16 / 24 | List item titles, card labels |
| `bodyLarge` | 16 / 24 | Paragraphs |
| `bodyMedium`, `bodySmall` | 14 / 20 | Supporting text (`bodySmall` is secondary-coloured) |
| `labelLarge` | 16 / 22 | Buttons, tabs, segmented options |
| `labelMedium`, `labelSmall` | 13 / 18 | Tags, metadata, section overlines |

Japanese text uses `Ri.jp`: `hero` (the line being studied or played), `body` (lines in lists and
practice prompts), `inline` (readings), and `ruby(base)` for furigana (60% of the base, at least
12sp). These carry the ja-JP locale, so kanji get Japanese glyph forms, and they follow the
Japanese text size setting. The meaning of a line uses `Ri.english` and its romaji `Ri.romaji`, so
each follows its own size slider.

Labels are written in sentence case. Never set text in capitals: it is slower to read, and some
voices spell it out.

TalkBack picks its voice from the text, not from the style. Use `japanese(text)` for Japanese and
`tagged(text)` for English with Japanese in it. The shared labels, headings, buttons and rows
already call `tagged`.

## What the learner can change

`DisplaySettings` (core) holds everything native; kanji, romaji under lines and word spacing stay in
the learner state because the website shares them. `ui/screens/DisplayOptions.kt` draws all of it in
three groups (Text, Japanese, Colours). The same options are Settings pages and, behind the text
size button in a header (`DisplayButton`), a panel over the screen being read. Both keep a sample line
in view.

| Choice | Values |
|---|---|
| All text, Japanese included | 85 to 200% |
| Japanese text | 18 to 96 sp, times the size of all text, up to 120 sp |
| Kana reading and furigana, romaji, English of a line | 70 to 250% each |
| Space between kana, space between words | None, Narrow, Normal, Wide, Extra wide |
| Space between lines | Compact, Comfort, Extra |
| Kanji | On or off; the reading under the line, above the kanji or hidden |
| Romaji | Separately under lines, in the Player and in the word window |
| English | Under lines: shown, or shown when tapped. In the word window: shown, or behind "Show English" |
| Two-finger resize | On or off |
| Words | Every other word in a second colour, underlines |
| Font | The phone's, or BIZ UDPGothic (Japanese) and Atkinson Hyperlegible (English) |
| Bold | On or off |
| Colours | System, Light, Dark, Black on white, White on black, Yellow on black, Cream |

"Large and clear" sets the largest useful values at once, and "Reset text and Japanese" undoes
everything. A new option goes into `DisplaySettings` with a default that changes nothing, into one of
the three groups, and into this table.

## Japanese lines

Show a line with `LineText(model, state, line)`, never with `Text`. It applies every choice above and
makes the words tappable. A tap opens the word window (`WordSheet`) at the nearest word: meaning,
reading, dictionary form, sound, and Save to an island. For TalkBack a line is one item whose double
tap opens the first word; Next word and Previous word reach the others. A line that is part of a
question passes `tappable = false`, so it does not give the answer away; in the Exam centre it becomes
tappable once the question is answered.

Course lines are cut into words when the content database is built (`WordSplitter`, `cuts` column).
The learner's own lines are cut on the phone when a word is opened. A particle keeps close to its
word, and a line breaks only between phrases.

## Spacing and shape

`Space`: 4, 8, 12, 16, 24, 32, 48 (`xs` to `xxxl`). Screens pad their edges with `Space.gutter`
(16dp) and cards their content with `Space.card` (16dp). Gaps: 8 inside a row, 12 between cards,
24 between sections.

`Radius`: `sm` 8 (tags, chips, segmented items), `md` 12 (buttons, inputs, option tiles,
segmented tracks), `lg` 16 (cards, sheets, dialogs), `CircleShape` for round buttons and progress
bars. A shape nested in another uses the outer radius minus the inset.

## Components

- An icon button is `RiIconButton(name, icon, onClick)` **(tested)**. The name is what TalkBack says and
  what the tooltip shows on a long press, on hover and on keyboard focus. Name the action, not the icon.
- A number is set with `SliderRow` **(tested)**: the value in words, minus and plus buttons so no drag is
  needed, and a track that shows how full it is by shape as well as by colour.
- Dialogs, menus and sheets are `RiDialog`, `RiMenu` and `RiSheet` **(tested)**. They have a
  `borderStrong` edge, because on a black background a shadow cannot be seen.
- Keyboard, switch and remote focus shows as a two-colour ring, set once in `ShimaSanpoTheme`.

- One filled (`PrimaryButton`) action per area. Beyond three actions, move the rest into a menu.
  Buttons use 16dp sides (not Material's 24dp) so labels keep their room.
- Rows of two or three related buttons share the width equally and stack full-width above a font
  scale of 1.3 (`EqualButtons` in the lesson tabs). A row whose labels cannot fit side by side
  (Resume audio and Open island on the home card) is stacked at every size rather than wrapping a
  word mid-label. Where buttons keep their natural width, use `FlowRow` so they wrap whole.
- A list row keeps the actions the learner uses every time in view (a line's Japanese and English)
  and puts the rest in its own `OverflowMenu`, labelled with the row ("More for line 3").
- `Choices` shows two or three short options (12 characters or fewer) as equal-width segments. More
  options, longer labels or a font scale above 1.3 switch it to a `ChipRow` that wraps onto more
  lines, so no option is hidden off screen; the selected chip carries a tick.
- Tiles that share a row (level tiles, `FlowRow` items with `weight`) scale their minimum width with
  `Ri.fontScale`, so at large text they go one per row instead of breaking words.
- Drop-down pickers that share a row go in `PickerRow`: each gets at least 150dp (more where a value
  is long) scaled with the text size, so they sit side by side when they fit and stack otherwise. A
  value never breaks inside a word.
- Every screen has one `ScreenHeader`. Screens opened from another use `Page(title, onBack)` (or put
  `ScreenHeader(onBack = …)` above their own list) so the header stays put; a tab's first screen shows
  a large title that scrolls. A pushed header is one line (56dp): its title shrinks a step and then
  ends in an ellipsis rather than wrapping, so a long island name cannot eat the screen. Show the
  full name in the screen's own hero instead. `context` is one short line of facts under the title.
- Every `ScreenHeader` has the text size button, which opens the display options over the screen. Two fingers
  change the size of all text anywhere (`PinchToResize`), and can be switched off.
- Header actions: at most one icon besides that button and `OverflowMenu`. Modes such as Focus mode live in the
  overflow menu, not as extra header icons.
- `LinkRow` leads with an `IconTile` (a 44dp tile in an accent's container colour with its `fg`
  icon). Give related links different accents so each is easy to spot; keep a link's accent the same
  wherever it appears. Section headings are `titleMedium` in `primary`.
- Tags: `LevelTag(level)` for levels, `Tag(text, colors = accent)` for other coloured tags.
- Secondary screen actions go in `OverflowMenu`; destructive ones are marked and confirmed with
  `ConfirmDialog`. Buttons: `PrimaryButton` (one per area), `TonalButton`, `SecondaryButton`,
  `QuietButton`, `DangerButton`.
- Two buttons on one screen never have the same spoken name (`AccessibilityTest` fails when they do): pass `spoken` with the row's number or name
  ("Hear line 3 in Japanese"). A button that opens something passes `expanded`.
- When a round moves on, the new question takes the reading position with `Modifier.startsHere(key, now)`, so
  TalkBack and a keyboard start at it and not at the top of the screen.
- A round keeps its questions and its place when the learner changes tab, turns the phone or leaves the app:
  keep ids in `rememberSaveable`, not the lines themselves.
- A screen with text the learner typed and has not saved wraps its Back in `askBeforeLeaving(typed, onBack)`.
- Empty lists use `EmptyState` (icon, title, one line, next step). Counts use `StatGrid`, whose tiles
  take the green, blue, violet and amber fills in turn so neighbouring counts are easy to tell apart
  (there the colour separates tiles; it does not stand for a level).
- Disabled controls drop their fill and strong edge so they never look available.
- Theme: one of the seven in the table above, stored as the native `themeMode` preference. The system
  bar icons follow the app's theme.

## Navigation

- On a keyboard, Ctrl and 1 to 5 open the tabs, because Tab reaches them only after the whole page.
- Tabs: Islands, Study, Review, Progress, Settings. Study gathers the learning tools in titled groups;
  Settings is a tab root. Screens opened from a tab keep that tab highlighted.
- Tab labels share one size: the largest (up to `labelMedium`) at which the longest label fits its
  item, so at large font sizes the labels shrink together instead of unevenly.
- A window 600dp wide or more has the tabs in a rail at its side. That includes a phone in landscape,
  where a bar at the bottom and the mini player would leave room for about one line at large text.
- The Player is not a tab. The mini player opens it as a pushed screen with Back, and the mini
  player shows only when something can be resumed.
- A tab's first screen uses `Page(title)` without `onBack`; everything opened from it uses
  `Page(title, onBack)` or a pinned `ScreenHeader(onBack = …)`.
- Settings has four groups: Look, Learning, Sound and Your data. Each row says its current value
  under its name.
- Link labels match the title of the screen they open (Study's "Kanji journey" opens "Kanji
  journey"), and a section heading never repeats a link label inside it.

## Checking a change

- Unit tests include `ThemeContrastTest` (contrast and type floors), `DesignRulesTest` (the rules
  marked **(tested)**) and `ChoicesTest`.
- `AccessibilityTest` runs Google's Accessibility Test Framework over the tabs, the study tools, the
  settings pages and, in every theme, the reading screens. It scrolls each page to its end. It uses
  the v2 Compose test rule, which runs effects on the main thread as the app does; the older rule ran
  them on worker threads and failed now and then for reasons the app does not have.
- `LargestTextTest` opens the lesson tabs, tools and settings at 200% app text and fails when a control is
  cut off with nothing to scroll. Every page scrolls; when a button changes something above it, bring that
  part into view (`BringIntoViewRequester`, as in Practice and Recall).
- Script classes in a regular expression are `\p{sc=Han}`, never `\p{IsHan}`, which crashes Android 8
  **(tested)**.
- Instrumented tests reach tabs through `androidTest/.../Navigation.kt`, which matches the tab
  role because a screen title can share a tab's label.
- Lint's XML report puts `<issue` alone on its line: count issues with
  `rg -c '^\s*<issue$' app/build/reports/lint-results-debug.xml`.
- Look at every changed screen at font scale 1.0 and 2.0 (Android's largest), in Light and in one of the
  black themes, in portrait and landscape, and at app text 150%.
