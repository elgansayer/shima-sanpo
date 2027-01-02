# Android experience verification

[Shared display and controls](SHARED-UX-AUDIT.md) describes the Compose components and typography. The Japanese course retains one-handed transport and Japanese-specific study. The multilingual Library tags each form in its own language.

| Stage | Android screen and observation |
| --- | --- |
| Visual coverage | The short landscape Player at 200% split “Japanese” beside its countdown. Prompt and countdown now wrap independently. `PlayerLayoutTest` checks actual word boundaries. |
| Accessible input | Lesson, Dictionary, Review and Library use shared headings, distinct names, keyboard focus and space for 48dp controls. `KeyboardTest`, `AccessibilityTest`, `LargestTextTest` and `StudyTypographyTest` cover native actions, layout and language spans. |
| Settings | Settings and lesson options reuse `ScreenHeader`, `RiDialog`, `Choices`, `Toggle` and `SliderRow`. The preview uses local content and the current language. |
| Island transfer | KanaPanel Japanese v1 keeps identity through date-only replay and amended text. Thai v1 reports the Japanese course's language rejection. Thai v2 reaches a lesson and reveal-only review. The receipt waits for storage and opens an imported lesson while keeping the learning preference. A future pack version shows the same version message as the Japanese course. Anki has a separate fixture. |
| Saved study | Example saving distinguishes added, duplicate and failed writes. `LibraryTest` exercises source pack name collisions, multiple languages, different meanings and unrelated receipts. |
| First use | Clean Library reaches the language choice. A populated Japanese lesson opens the Player in one action. The multilingual receipt opens a lesson in one action, while cancelling preview keeps the Japanese course reachable. |
| Feedback and motion | Reduce motion follows the platform by default and stops decorative transitions when requested. `PageMotionTest` changes the preference in mid-transition. Four Android labels match the web catalogue across 25 locales. |
| Speed and recovery | Airplane mode reached the Thai lesson and review. Listen reported unavailable Thai voice. A stable Japanese ID retains progress through a changed import. See timings below. |
| Integration | See the PR for exact revisions and results, and commands below for reproduction. Automated layout, assistive technology and release checks have separate coverage. |

## Screen inventory

Use `android/tools/ui-walk.py SERIAL --library-only --shots DIRECTORY` for Library landing, language choice and highlighted Japanese selection. With the course fixture installed, `android/tools/ui-walk.py SERIAL --shots DIRECTORY` captures Islands and lesson, Study, Create, Review and Progress. Study routes include course journey, native listening, exams, vocabulary, kanji, translate and talk, Coach and Lab. Settings routes include type, Japanese, colours, practice and reminders, speed, device and optional online voices, downloads, playback routine, backups, AI and About.

Baseline `99269a7` produced 3 Library and 26 course screenshots. Visually inspected examples include the empty Library, Japanese lesson, dark 320dp portrait lesson at system text 200%, short landscape Player and light 610dp settings. Other captures record automated navigation. Thai v2 probe confirmation, lesson, unavailable voice, and review before and after Reveal were captured in airplane mode. Captures use test-owned material and stay local.

Focused installed tests cover pack preview and rejection, file handoff, reveal, search, nested sentence details, choice groups, restoration and keyboard behavior. Signed purchases, provider credentials or paid speech, real microphone capture and external share recipients require their own environments. The walkthrough covers route entry and representative states. Desktop widths concern the web surface.

## Options by intent

| Intent | Scope and behavior |
| --- | --- |
| App text size and theme | Device-local settings. Compose handles system scale once. Theme follows System by default, with light, dark, cream and contrast palettes. |
| Original, readings and meanings | Japanese course retains its size and kana, romaji, ruby and meaning controls. Other languages have independent original, reading and meaning sizes. An unset meaning size inherits the old reading size. Changes appear on the active line and local preview. |
| Direction and language | Menu, study and meanings are separate selections. The text form uses its BCP 47 locale and first-strong direction. The menu locale directs navigation. |
| Motion | Reduce motion is device-local. System motion preference still applies. The static graphic and playback controls stay available. |
| Listening and practice | Voice, speed, playback order, repeat, review and reminders retain their course or Library scopes. Review, audio and location persist through appearance changes. |
| Saved study, data and privacy | Local packs and review records use Shima's Library and backup. Provider secrets, Android permissions, the media session and KanaPanel accounts keep independent ownership. |

## Reproduction

Run from the Shima checkout with its supported SDK and JDK. Load both APKs from the same revision onto a dedicated test device.

```sh
python3 android/tools/check-shared-labels.py
android/gradlew -p android :app:assembleDebug :app:assembleDebugAndroidTest \
  :core:test :app:testDebugUnitTest :app:lintDebug
adb -s SERIAL shell am instrument -w -r \
  -e class com.elgansayer.shimasanpo.WordsAndIslandsTest,com.elgansayer.shimasanpo.LibraryTest \
  com.elgansayer.shimasanpo.test/com.elgansayer.shimasanpo.CourseTestRunner
```

The interop spec records the [production exporter, examples and hashes](../../spec/island-pack/examples/interop/README.md). For the offline Thai case, disable networking on a test device, share `kanapanel-th-v2.json`, accept Import and choose Open lesson. The lesson shows `เราพักที่ท่าเรือกันเถอะ` and “Let’s rest at the pier.” In review, select Reveal to show the Thai original. Repeating the file gives an already-in-Library receipt.

The API 37 x86_64 emulator ran at 1080×2400 and 420 dpi. With the Japanese test course installed and airplane mode on, the baseline build's three `adb shell am start -W` process-cold launches reported 2464, 1698 and 1506 ms `TotalTime`. Three home-and-return warm launches reported 38, 35 and 47 ms `WaitTime`. The OS and file caches were warm. Output audio was disabled. Polling Android's media session for 5.1 seconds after tapping Start listening did not give a playing timestamp. These figures measure app launch only.

Physical TalkBack, audible playback latency, native-speaker review, licensed provider audio, Play transactions and signed release checks remain outside this emulator run. Compose assertions and the semantic tree give different coverage from a person following the flow with assistive technology.
