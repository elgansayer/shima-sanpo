# Shared display and controls on Android

The Android changes use the KanaPanel reader and Shima browser convention of giving each original, reading and meaning its own language and paragraph direction. First-strong direction handles text from a different writing system or quoted phrases. Compose falls back to the form's locale for neutral text. Language metadata also reaches TalkBack. The interface direction comes from the menu locale.

| Screen family | Current behavior and decision |
| --- | --- |
| Japanese course, Islands, lessons and Player | `AppRoot` provides `ShimaSanpoTheme`. `LineText` and `WordsText` keep Japanese type, alignment, ruby and per-word playback emphasis. The all-text setting scales Japanese once in `JpType`. The Japanese slider displays the chosen size before that scale is applied. |
| Library, personal reader, review, Create, Explore and occurrence search | Use locale-tagged text and inputs. Keep script-specific sizes and form visibility, including reveal-only meanings. In other study languages, meanings follow the reading size until the learner sets their own value. Long text wraps and speech offsets still address the source. The Reading settings preview uses the selected language and an available local line. |
| Navigation, settings, dialogs and choices | Continue using `ScreenHeader`, `RiCard`, `Choices`, `Toggle`, `SliderRow`, `RiDialog` and `RiSheet`. Form selection and save destination use the standard radio group. If measured labels exceed the available width, the choice group wraps with 48dp targets. |
| Dictionary, vocabulary, kanji, exams, course tools and AI | Keep existing study interactions and question layouts. Continue using the shared theme and controls. The sentence explanation panel now uses standard actions and announces errors without moving focus. |
| Playback, voice setup, downloads and data | Retain audio order, pause and seek actions, media keys, independent bookmarks, optional permissions and offline behavior. Provider credentials, device voices and backup rules belong to the platform. |

Android stores its display options under its current preferences. The browser uses its current settings storage, and KanaPanel retains its separate appearance and reader preferences. Android text is sized in sp and controls in dp. KanaPanel and the browser use their current CSS units. Android system scaling is handled by Compose. Layout decisions can read the effective scale, and the app preference applies separately.

The Japanese type scaling follows the corresponding `JpType` change proposed in [PR 38](https://github.com/elgansayer/shima-sanpo/pull/38). This branch keeps the rest of that draft independent.

The canonical synthetic display fixture and its update command are in [spec/display](../../spec/display/README.md). Native instrumentation uses the same fixture as the Shima browser test and checks preserved text, locale spans, direction, wrapping and app text scale under an emulated enlarged system font. Unit tests cover default Japanese size, the scale cap and the unscaled slider value. Device tests and native speaker review provide separate evidence.
