# Design system

Theme roles resolve in `app/src/main/java/com/elgansayer/shimasanpo/ui/theme/Theme.kt`. See the
[Renshuu UI guide](../../docs/ui/README.md) for the portable token source and Android gallery.
`ThemeContrastTest`
checks the floors below in every theme, `DesignRulesTest` checks the source for the rules marked
**(tested)**, and `AccessibilityTest` checks the screens on a device. A change that breaks one fails
`make test` or `make test-device`.

Shima Sanpo is built for learners with low vision. Keep strong edges, readable text and large
targets. Light uses white on mint with deep teal ink. Dark uses mint highlights on deep teal.
Level colours help people find their way. A level name always accompanies them.

Use [DESIGN.md](../../DESIGN.md) for the portable palette and screen guidance.
The [design memory](DESIGN-MEMORY.md) explains the choices and links the comparison
with other language apps. [Art direction](DESIGN-ART.md) covers the original images and movement.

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
| App menu text | 85 to 200%, on top of Android font size |
| Interface and study text | Interface 80 to 140%, study text 80 to 250% |
| Lines, cards and icons | Tight, normal or relaxed spacing and small, medium or large icons |
| Display size | Compact, Standard (default), Large |
| Accent colour | Teal, Blue, Violet, Amber, Pink in System, Light and Dark |
| Japanese text | 18 to 96 sp, times the size of all text, up to 120 sp |
| Kana reading and furigana, romaji, translation | Furigana 75 to 200%, romaji 70 to 250%, translation 80 to 200% |
| Space between kana, space between words | None, Narrow, Normal, Wide, Extra wide |
| Space between lines | Compact, Comfort, Extra |
| Kanji | On or off; the reading under the line, above the kanji or hidden |
| Romaji | Separately under lines, in the Player and in the word window |
| English | Under lines: shown, or shown when tapped. In the word window: shown, or behind "Show English" |
| Two-finger resize | On or off |
| Words | Every other word in a second colour, underlines |
| Font | The phone's, or BIZ UDPGothic (Japanese) and Atkinson Hyperlegible (English) |
| Bold | On or off |
| Colours | System, Light, Dark, Paper, Midnight, OLED, Matcha, Sakura, Ocean, High contrast, and the original contrast themes |
| Layout | List or grid, automatic or manual content width, optional wide split view, navigation placement |

Setup offers Compact, Comfortable, Spacious or Easy Reading as starting points. Custom opens
the independent size and spacing controls. You can skip display and practice preferences.
The reader's text-size button opens display choices without leaving the current line. Compact
limits the number of labels shown in navigation while preserving accessible names and targets.

Appearance JSON exports the theme, accent, density, sizes and spacing independently of lessons,
voices and device-specific layout. A partial import keeps choices for fields it omits. Custom
accents are adjusted if needed for legibility and fixed contrast palettes keep their own colours.
Wide library layouts can show the island list beside the reader, while the Japanese player can
split its sentence and transport controls.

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

`Space`: 4, 8, 12, 16, 24, 32, 48 (`xs` to `xxxl`). Screen gutters and card padding use 12dp
in Compact, 16dp in Standard and 20dp in Large. Standard retains the original component sizes.
Compact and Large adjust shared controls and rows while keeping touch targets at least 48dp. Android
font scaling and the app text slider apply independently of display size.

`Radius`: `sm` 8 (tags, chips, segmented items), `md` 12 (buttons, inputs, option tiles,
segmented tracks), `lg` 16 (cards, sheets, dialogs), `CircleShape` for round buttons and progress
bars. A shape nested in another uses the outer radius minus the inset.

## Components

- An icon button is `RiIconButton(name, icon, onClick)` **(tested)**. The name is what TalkBack says and
  what the tooltip shows on a long press, on hover and on keyboard focus. Name the action, not the icon.
- `SliderRow` **(tested)** shows a value with units, a thumb with a centre mark and a track with a
  distinct filled portion. Keep minus and plus buttons available for precise changes without dragging.
  Use `PresetSlider` for named or uneven stops. Preserve a supported value brought in from a backup.
  Commit expensive changes such as seeking and switching lesson sections on release. Previous line and
  Next line are the step buttons for the player. The slider has the same range as the playable lines.
  On a long list, use the page picker to show the first result before committing the jump.
  Request a system haptic tick only when the learner changes a stop. Use the lighter tick for
  fine adjustments. There is no tactile feedback when playback advances or the app restores a value.
- Use sliders for order and quantity. Keep names that people compare, such as voices, scripts,
  levels and question types, visible as choices. Keep two-state options as switches.
- Dialogs, menus and sheets are `RiDialog`, `RiMenu` and `RiSheet` **(tested)**. They have a
  `borderStrong` edge, because on a black background a shadow cannot be seen.
- Keyboard, switch and remote focus shows as a two-colour ring, set once in `ShimaSanpoTheme`.

- One filled (`PrimaryButton`) action per area. Beyond three actions, move the rest into a menu.
  Buttons use 16dp sides (not Material's 24dp) so labels keep their room.
- Rows of two or three related buttons share the width equally and stack full-width above a font
  scale of 1.3 (`EqualButtons` in the lesson tabs). Use `FlowRow` for buttons of different widths so
  labels wrap as a unit. A single timer icon can sit beside the full-width listening action.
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
  full name in Lines when the header truncates it or Focus mode hides it. `context` holds one short
  line of facts under the title.
- Header actions: at most one icon besides `OverflowMenu`. Modes such as Focus mode live in the
  overflow menu, not as extra header icons.
- `LinkRow` leads with an `IconTile` (a 44dp tile in an accent's container colour with its `fg`
  icon). Give related links different accents so each is easy to spot; keep a link's accent the same
  wherever it appears. Section headings are `titleMedium` in `primary`.
- Tags: `LevelTag(level)` for levels, `Tag(text, colors = accent)` for other coloured tags.
  Use `LevelChoices` for a group of selectable level filters.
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

## Illustration and motion

- `IslandPostcard` uses the day or night scene in `drawable-nodpi`. The otter enters once and
  travels across the water as the line position changes. In a wide, short window the picture and
  controls sit side by side. Keep labels on the card surface so their contrast is predictable.
- Player carries the same boat in a thumbnail. On a large tablet the scene can span the reading
  area when the sentence and playback controls have enough space. Use the thumbnail at larger
  text settings. Show the scene in one place at a time.
- The reading otter accompanies a quiet state. Reserve the star for a finished walk, a completed round or a goal.
  Always spell out the result. The illustrations are decorative and have no accessibility focus.
- Keep incoming text and controls fully opaque. Avoid a slow page fade. `WalkNavHost` gives
  settings details a 12 dp step over 216 ms. `libraryTurn` mirrors the step in the language
  picker and editor without creating another page or keyboard. Reverse the step on Back.
- `TabMarker` follows the positions of the real icons. The mint indicator shrinks into a
  bead, hops to the new tab and opens over 300 ms. Its path runs above the bottom bar icons
  or along the outside of the rail. Keep Material’s targets, labels and selection semantics.
- The [motion study](DESIGN-MOTION.md) shows the 288 ms change from postcard to Player.
  Reserve the picture’s moving height and place the caption beside its trailing edge. Skip
  the move if the picture is clipped or below the sentence. Welcome switches directly to
  the same bay. Keep input available throughout.
- The boat arrives in 850 ms, changes line in 600 ms and leaves a short wake. The star takes
  780 ms. One glint belongs to the lantern room on arrival. Keep all illustrations quiet at rest.
- The slider ring grows in place in 140 ms. Keep grip, focus and artwork independent of the
  slider value and its commitment point. Play and Pause share a 180 ms icon. Use the content
  slot of `RiIconButton` to retain its tooltip, name and target. Key a saved mark by the item.
- Change the accessible action and the answer immediately. The check or hint can finish in
  420 ms even if the next action is already available. Keep the sentence still. Respect Android's
  animation scale and show a complete result after restoration or when motion is off.

## Navigation

### Multilingual library

- On an empty installation, show one `IslandPostcard` with a language pair and Find courses.
  With a matching island, the primary button opens it. The search action moves below the island list.
  The menu language controls labels and layout direction. It leaves both study languages alone.
- Keep language names searchable with and without accents. Show a translation matching the learner
  first, with the remaining count and size. Explain missing translations before Download.
- Use one original and one optional meaning to start a personal island. Hold large drafts in the
  view model through rotation. Keep Save above the keyboard and offer a list for bulk input.
- Share the real bookmark between library and reader. A line slider needs two or more lines.
  Keep arrows for precision. A single line gets the action by itself. During recall, keep the
  answer out of accessibility focus until revealed. Keep the current answer through a resize.
- Use native navigation without page animations. See [the library study](DESIGN-LIBRARY.md).

### Extended Japanese course

- Tabs: Islands, Study, Review, Progress, Settings. Study gathers the learning tools in titled groups;
  Settings is a tab root. Screens opened from a tab keep that tab highlighted.
- Tab labels share one size: the largest (up to `labelMedium`) at which the longest label fits its
  item, so at large font sizes the labels shrink together instead of unevenly.
- Show tabs in a side rail at 600dp wide or 480dp in landscape. A bottom bar and the mini player
  would leave room for about one line at large text on a landscape phone. In landscape below 600dp,
  Player uses the width of the rail for playback controls and keeps Back to leave the player.
- Centre reading columns in the available space beside the rail. Keep Back and the other
  header actions close to the content. Standard headers stop growing at 760dp. Lessons allow
  860dp plus gutters for paired cards and Player allows 1,120dp for text and controls.
- The Islands title on the postcard opens the current lesson. The main button starts, resumes or
  opens the player. The timer opens a sheet with a separate confirmation. Search opens a screen of
  its own and returns to the same query when the learner backs out of a hit. Re-selecting Islands
  on that first screen brings the current lesson back into view.
- The mini player opens Player with Back. On Islands it appears once the postcard scrolls away.
  Keep it hidden during initial setup and before a first listen. In Player, pin transport below
  the sentence or beside it in a short window, keeping the reading area scrollable. When someone
  chooses a different line, reveal the new sentence from its start. Apply the same rule to Repeat.
  Leave the scroll position alone while the app advances automatically.
- With a keyboard, Ctrl+Tab and Ctrl+Shift+Tab cycle through the visible main tabs. Ctrl+F opens
  search from Islands. Leave ordinary Tab, arrow keys and text entry alone.
- Inside an island, Lines, Repeat, Cards, Quiz and Patterns share one row. At large text sizes
  keep each label whole and let the row scroll. Reserve Study for the main destination.
- Course lesson actions start at the section on screen. Keep the audio bookmark independent.
  Review the sentences shown as due on the map and return to that map when done.
- Keep practice feedback visible until the learner advances. The IDs and answer for a round must
  survive changes to the due list and recreation. Put totals and breakdowns after today's progress.
  The week chart becomes labelled rows at large text sizes.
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
  cut off with nothing to scroll. It also checks the rendered width of each tab label against its button.
  Include a 320dp phone at Android font scale 2.0 to catch clipped labels. When a button changes something
  above it, bring that part into view (`BringIntoViewRequester`, as in Quiz and Cards).
- Script classes in a regular expression are `\p{sc=Han}`, never `\p{IsHan}`, which crashes Android 8
  **(tested)**.
- Instrumented tests reach tabs through `androidTest/.../Navigation.kt`, which matches the tab
  role because a screen title can share a tab's label.
- Lint's XML report puts `<issue` alone on its line: count issues with
  `rg -c '^\s*<issue$' app/build/reports/lint-results-debug.xml`.
- Look at every changed screen at font scale 1.0 and 2.0 (Android's largest), in Light and in one of the
  black themes, in portrait and landscape, and at app text 150%.
