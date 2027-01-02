# Renshuu UI components

The first pilots are the level filters and actions on Android Islands and the actions and tags on the web Japanese Islands shelf. Screens own labels, selected values, settings writes and event handlers. The components provide consistent presentation and use the platform's own control semantics.

| Family | Android | Web |
|---|---|---|
| Action buttons | `PrimaryButton`, `SecondaryButton`, and `QuietButton` in [ActionButtons.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/ActionButtons.kt). Use `RiIconButton` with an explicit name for an icon-only action. | Native `button` with `.ri-action` in [style.css](../../web/src/style.css). Add `.primary` for the main action or `.secondary` for the transparent style. |
| Labelled tags | `Tag` and `LevelTag` in [Tags.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/Tags.kt). Use `LevelChoices` for selectable level filters. | `span.ri-tag` for passive text. The shelf keeps neutral level tags. Use native controls for a choice or action. |
| Empty states | `EmptyNote` for single-line notices and `EmptyState` in [Components.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/Components.kt) for a heading, explanation and optional action. | `.ri-empty` container in [style.css](../../web/src/style.css) with a heading, short message and optional `.ri-action` button. |
| Choice controls | `Choices` and `ChipRow` in [Choices.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/Choices.kt) with optional `disabled: Set<T>` and `group` name. | `<fieldset class="ri-choices">` with `<legend>`, `<label class="ri-choice">` and native `<input type="radio">`. |
| Dialogs | `RiDialog` in [Components.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/Components.kt) with optional `scrollable = true` for long content. | Native `<dialog class="ri-dialog">` with fixed header/footer and scrollable `.ri-dialog-body`. |

Android keeps Material 3 and `ShimaSanpoTheme`. The visible button text supplies its accessible name. A level choice shows its label and exposes its selected state through radio semantics; `disabled` options stay visible with `enabled = false` semantics. On web, keep visible button text and the current delegated feature handlers. Use native `disabled` for unavailable actions and radios, `aria-pressed` only for toggles, and preserve the focus-visible outline. Native `<dialog>` provides Escape dismissal, modal focus containment and caller-owned focus return to the opener. Use a link for navigation to a URL.

## Tokens and ownership

Edit [ui-tokens.json](../../design/ui-tokens.json) for the initial portable roles. Both pilots use the same base 8-unit spacing between an action icon and its label. Layout sizes become dp on Android and CSS px on web. Android typography remains in scalable sp and web typography remains in its existing CSS. The initial source shares no type size.

- Android light and dark resolve to the base palette. [Theme.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/theme/Theme.kt) owns system theme selection, cream, high-contrast palettes, and other Android-only roles. Read `Ri.c`, `Space`, and `Radius` in components. Use `Ri.c.level` for N5 green, N4 blue, N3 violet, N2 amber and personal-island pink. Keep the level or category readable in text.
- Web light and dark resolve their existing text, panel, border and action colors via the overrides in the source. Existing aliases such as `--text` and `--accent` are the feature-facing API. The web button keeps its 8px base radius and its existing context-specific 10px primary radius. Android uses the 12dp base action radius. Web tags keep their 6px corners and neutral ink and fill. Unthemed web pages still use the dark base style.
- Android's contrast floors are 6:1 for body and reading text, 4.5:1 for accent ink and 3:1 for strong control edges. On web, check the text and keyboard focus ring on the actual theme surface. The shelf's subtle border is part of the established web palette.

The checked-in adapters are `ui/theme/UiTokens.kt` and `web/src/ui-tokens.css`. Android compiles the Kotlin values and the website inlines the CSS into its shell. The inlined CSS follows the existing service-worker caching path.

From the repository root with Node.js, update the mirrored values in [DESIGN.md](../../DESIGN.md) after editing the source, then run:

```sh
node design/ui-tokens.mjs
node design/ui-tokens.mjs --check
```

Review the generated diffs and the design mirror together. The factory verification gate runs the same drift check.

## Pilot examples

On Android Islands, the feature passes the selected level and owns its update. This example uses the browse shelf's existing options and state. [IslandsScreen.kt](../../android/app/src/main/java/com/elgansayer/shimasanpo/ui/screens/IslandsScreen.kt)

```kotlin
LevelChoices(
    options = STAGES.keys.map { it to it } + ("mine" to "My islands"),
    selected = tab,
    onSelect = { next ->
        tab = next
        if (next != "mine") model.update { it.withSetting("levelFilter", next) }
    },
)
```

On the web shelf, the feature's `open-modal` handler receives the action attributes. The button's visible text provides its name. Closing the dialog returns focus to its opening button when it is still on screen. [app.js](../../web/src/app.js)

```html
<button type="button" class="ri-action primary" data-action="open-modal" data-modal="builder">
  New island
</button>
```

## Library

| Family | Android | Multilingual web |
|---|---|---|
| Actions | The Library uses shared primary, secondary, tonal and quiet actions. The initial language picker uses a compact quiet action for App language and keeps the explicitly named icon at larger text sizes. | The language picker, opening and resuming lessons, finding courses, downloading and removing courses, and saved-word actions use native buttons with `.ri-action`. Download actions in the catalog keep the Library's amber treatment. |
| Passive tags | Meaning languages in the course download confirmation use `Tag`. | Course meaning languages and shelf language and line counts use `.ri-tag`. |
| Choices | Language rows and tiles share radio selection semantics and retain search, bilingual labels and the picker layout. Onboarding keeps its separate confirmation, and opening a course is still an action. | Language choices use `.ri-action` with `aria-pressed`. The chooser keeps the visible check mark, bilingual labels and separate confirmation. The lesson trail uses `aria-current="step"` to mark the saved line. |
| Empty states | The Library landing, course catalog and offline downloads use `EmptyNote`. The catalog keeps its artwork and retry action. | The chooser and course hero use a compact `.empty-state` presentation within the existing layout. |

The multilingual web Library keeps its own palette, scalable text, visible focus ring and native selects. Its reader puts focus on the lesson heading when a course opens and on Continue lesson when the reader closes from the Islands screen. Course labels, download handlers, bookmarks and learner data stay with each platform's feature.

Deferred callers include Android's detailed Library rows, editor destination controls and island detail, and the web Library's lesson trail actions, native settings controls and reader toolbar. The web Japanese Course route actions and Study sentence tags remain separate candidates.

See the matched screenshots and keyboard course journey in the [web Library evidence](web/library/README.md).

## Open the galleries and run checks

**Android.** In the repository root with JDK 21, the Android SDK and an isolated emulator, set `SERIAL` to the emulator shown by `adb devices`. Install the debug build and launch its fixture activity.

```sh
make build
adb -s "$SERIAL" install -r android/app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" shell am start -n com.elgansayer.shimasanpo/.ui.gallery.UiGalleryActivity
```

Use the fixture controls to switch between Light and White on black, then try longer labels at 150% app text size. Use `make test` from the root for the unit tests and lint, including `ThemeContrastTest`, `DesignRulesTest` and `ChoicesTest`. Use `make test-device SERIAL="$SERIAL"` only after confirming the isolated target because Gradle uninstalls the app and its data. `IslandsComponentsTest` checks the level filter and the personal-island builder action. The debug gallery is separate from release navigation.

**Web.** In `web/` with Python 3, run `python3 -m http.server 17644 --bind 127.0.0.1` and open [the local gallery](http://127.0.0.1:17644/gallery/). Use the theme selector and Tab through the controls. The gallery lives in the source tree and is excluded from the published `dist/`. With Node.js, run `node --test tests/*.mjs` and `node build.mjs` from `web/`. Run `node --test tests/ui-browser.test.mjs` there for the focused pilot and gallery checks. The browser checks need Node.js with built-in WebSocket support and `google-chrome` on PATH.

**Repository gate.** In the repository root with Node.js, Python 3 and Bash, run `.factory/verify.sh`. Update listed checksums in `SHA256SUMS` after intentional tracked changes.

See the screenshots, test settings and coverage gaps in the [Android pilot evidence](android/README.md) and [web pilot evidence](web/README.md).

## Visual regression checks

The browser and Android CI jobs render the isolated galleries from the pull request. The Android job uses the debug APK staged by the device-test workflow for #79 and boots a separate emulator for the gallery. The original pilot evidence from #93 remains linked above. See the runtime versions, fixtures and local capture commands in the [browser guide](../../tools/visual/web.md) and [Android guide](../../tools/visual/android.md).

Install the comparator's dependency in a Python environment, capture each platform into a fresh directory, and compare from the repository root.

```sh
python3 -m venv /path/to/gallery-venv
. /path/to/gallery-venv/bin/activate
python3 -m pip install -r tools/visual/requirements.txt
python3 -m unittest discover -s tools/visual -p 'test_*.py'
python3 tools/visual/compare.py tools/visual/expected/web /path/to/web-captures /path/to/web-report
python3 tools/visual/compare.py tools/visual/expected/android /path/to/android-captures /path/to/android-report
```

The comparator checks all decoded pixels, image dimensions and capture names. The report directory must be fresh on each run. On failure CI uploads screenshots and the comparison report. For a changed capture, the report contains the expected and actual PNG and a diff with changed pixels in pink. If a capture or baseline is missing, the report identifies the missing file and includes the image that exists. Inspect the capture step log for missing runtimes and setup failures.

For an intentional visual change, capture twice with the pinned runtime and confirm that the two new capture sets match. First compare them with the current baselines so the pull request can show what changed. Review each changed image next to its expected image and diff, including the focused and enlarged-text cases. Copy only the reviewed actual PNGs into `tools/visual/expected/<platform>/`, then run the check against the updated baselines. Include the reason for the baseline update, the pinned runtime and the comparison evidence in the PR. A CI run never replaces a baseline.

## Checklist for the next migration

- Confirm the existing family's documented variants. Reuse one or extend it with a caller-controlled input and a gallery example.
- Keep handlers, persistence and translated labels with the feature. Preserve names, selected and disabled semantics, focus order and activation.
- Compare the real screen before and after with identical data, theme and text settings. Try a narrow screen, large text, both platform themes and an actual learner action.
- Update the source, generated adapters and mirrored design values together when an existing token changes. Report any visual or accessibility scenario you could not run.
