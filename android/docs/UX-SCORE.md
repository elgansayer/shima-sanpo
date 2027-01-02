# UX and accessibility score

> This is a historical record for 1.0.1. The [walk redesign](DESIGN-REVIEW.md) adds brief motion
> for the boat and completed goals. Check the [current motion rules](DESIGN-SYSTEM.md#illustration-and-motion)
> with Android’s Remove animations option. The scores below have not been reassessed for this version.

Two checklists of 20 points, 5 marks each: how the app looks, works and adapts, and how well it works
for blind and low-vision people. A point earns 5 when all of it is true, 2 or 3 when part of it is, and
0 when it is missing. "Before" is commit `da021ef` (26 December 2026); "Now" is version 1.0.1.

**What the score is not.** It says that every item on these lists is in the app and passed the check named
beside it, on emulators. It is not a verdict from the people it is for: no blind or low-vision person
has tested the app, and nobody has listened to TalkBack from start to end. Do that before calling the
app fully accessible (`DEVICE-CHECKLIST.md` has the steps).

| | Before | Now |
|---|---|---|
| UX, interface and customisation | 21 | 80 |
| Blind and low-vision use | 29 | 76 |

An earlier version of this page gave 100 on both. That was wrong. Its lists held only what had just been
built and nothing that needs a person, and reviews of the code afterwards found faults it had not seen,
among them a crash. The lists below are harder and say what is missing.

**30 of the 44 missing marks cannot be earned by writing code.** They need learners, blind and low-vision
people among them, and real phones. `DEVICE-CHECKLIST.md` has the steps, and the closed test on Google
Play is the way to reach them.

## UX, interface and customisation

| # | Point | Before | Now | What is missing |
|---|---|---|---|---|
| 1 | App text, Japanese, readings, romaji and English each have a size slider that reaches 200% or more | 2 | 5 |  |
| 2 | Space between kana, words and lines, from none to extra wide | 1 | 5 |  |
| 3 | Kanji on or off everywhere, with the reading above, below or hidden | 3 | 5 |  |
| 4 | Romaji and English on or off, separately for lines, the Player and the word window | 1 | 5 |  |
| 5 | Colour themes, shown in their own colours | 2 | 5 |  |
| 6 | Fonts, bold, and words told apart by colour or underline | 0 | 4 | Only one other font for each language |
| 7 | One tap on one word explains it, wherever Japanese is shown | 0 | 4 | Words are cut by a dictionary, not by a teacher |
| 8 | A word or a whole line goes to the Words island, another island or a new one | 0 | 5 |  |
| 9 | Personal islands have a name, a colour and a category | 1 | 5 |  |
| 10 | One or many islands are imported, exported and shared, in formats other apps read | 2 | 5 |  |
| 11 | Display options open over the screen being read, show a sample and can be reset | 0 | 5 |  |
| 12 | Settings are grouped and each says its current value | 3 | 5 |  |
| 13 | The same job looks and works the same everywhere | 1 | 4 | Checked by tests and by eye, not by a designer |
| 14 | Nothing answered, typed or recorded is lost by a tab, a turn of the phone or Back | 1 | 4 | The place in Study, Patterns and Story is not kept once the app is closed |
| 15 | Every error says what happened and what to do | 2 | 4 | A translation with a number in it is refused, not converted |
| 16 | Works on a small phone, a large one and on its side | 1 | 4 | A tablet gets a wide phone layout |
| 17 | Opens and scrolls without a wait | 0 | 3 | Only seen on emulators |
| 18 | A newcomer finds a first lesson and fitting settings alone | 1 | 3 | Not tried with a newcomer |
| 19 | The release build was used on real phones, old and new | 0 | 0 | Emulators with Android 8 and 17 only |
| 20 | Learners who did not build it used it for a week | 0 | 0 | Nobody yet |
| | **Total** | **21** | **80** | |

## Blind and low-vision use

| # | Point | Before | Now | What is missing |
|---|---|---|---|---|
| 1 | Text has a contrast of 6:1 or more in every theme | 5 | 5 |  |
| 2 | Controls, menus, dialogs and sheets have an edge of 3:1 or more | 3 | 5 |  |
| 3 | High-contrast themes: black on white, white on black, yellow on black | 0 | 5 |  |
| 4 | Every screen works at 200% text, upright and on its side | 2 | 4 | On its side at 200% there is room for few lines |
| 5 | Fonts made for legibility, in Japanese and English, and bold | 0 | 5 |  |
| 6 | Text size can be changed on the spot, by button or with two fingers | 0 | 5 |  |
| 7 | Every control has a spoken name of its own, and icons a tooltip | 2 | 5 |  |
| 8 | Touch targets are 48dp or more | 4 | 5 |  |
| 9 | Headings, roles and states: tab, switch, selected, open, disabled | 3 | 5 |  |
| 10 | Japanese carries a language tag, so a Japanese voice reads it | 0 | 5 |  |
| 11 | Answers are announced, and the reading position moves on with the task | 1 | 4 | Not listened to by a person |
| 12 | Words can be looked up and saved with a screen reader | 0 | 5 |  |
| 13 | Nothing needs a drag, a gesture or speed; timed papers can have extra time | 2 | 5 |  |
| 14 | A keyboard, switch or remote reaches everything, with a clear ring | 2 | 4 | The tabs come after the whole list of islands |
| 15 | Colour is never the only sign, and the app has no motion of its own | 5 | 5 |  |
| 16 | Automated checks run on every kind of screen | 0 | 4 | Screens with an AI answer are not covered |
| 17 | TalkBack was listened to from start to end on a phone | 0 | 0 | Not done |
| 18 | Voice Access, a braille display and the magnifier were tried | 0 | 0 | Not done |
| 19 | Low-vision learners used it for a week | 0 | 0 | Nobody yet |
| 20 | Blind learners used it for a week | 0 | 0 | Nobody yet |
| | **Total** | **29** | **76** | |

## What checks these

| Check | Covers |
|---|---|
| `ThemeContrastTest` | Contrast of text, edges and accents in all seven themes |
| `DesignRulesTest` | Named icon buttons with tooltips, sliders with steps, edges of windows, no text below the smallest size |
| `AccessibilityTest` (Android 14 and later) | Google's Accessibility Test Framework on the tabs, tools, settings, papers, a lesson and the windows; names, duplicate names, touch size, language tags |
| `LargestTextTest` | Every control on those screens can be reached at 200% app text |
| `LearningFlowTest` | Rounds survive tabs and rotation, words open after an exam answer, extra time, typed text, two fingers |
| `WordsAndIslandsTest` | Word window, saving, import and export, with the names TalkBack gets |
| `DisplaySettingsTest`, `LineWordsTest`, `IslandPackTest`, `WordIslandsTest`, `ExamWordsTest` | The rules behind the options, words and islands |

- Testing by blind and low-vision learners, with TalkBack and with Android's magnifier.
- Words in exam questions and in the Japanese names of islands cannot be tapped.
- Tab alone traverses the island list first. Ctrl+Tab and Ctrl+Shift+Tab switch main tabs
  directly. Ctrl+F opens search from Islands.
- Words are cut by a dictionary, not by a person (see `KNOWN-GAPS.md`).
