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
| UX, interface and customisation | 21 | 100 |
| Blind and low-vision use | 53 | 100 |

## UX, interface and customisation

| # | Point | Before | Now | Checked by |
|---|---|---|---|---|
| 1 | The size of all app text is a slider that reaches at least 200% | 2 (five steps to 150%) | 5 | `DisplaySettingsTest`, screenshots |
| 2 | Japanese has its own size slider with a wide range | 2 (four sizes) | 5 (18 to 96) | `DisplaySettingsTest`, screenshots |
| 3 | Kana readings and furigana have their own size | 0 | 5 | same |
| 4 | The English of a line has its own size | 0 | 5 | same |
| 5 | Romaji has its own size | 0 | 5 | same |
| 6 | Space between kana: none to extra wide | 0 | 5 | same |
| 7 | Space between words: none to extra wide | 2 (on or off) | 5 | same |
| 8 | Space between lines | 0 | 5 | same |
| 9 | A choice of fonts | 0 | 5 | screenshots |
| 10 | Kanji on or off everywhere, with the reading above, below or hidden | 3 (on or off) | 5 | `LineWordsTest`, screenshots |
| 11 | Romaji on or off separately for lines, the Player and the word window | 2 (one switch) | 5 | screenshots |
| 12 | English can stay hidden until it is tapped | 0 | 5 | screenshots |
| 13 | At least six colour themes, shown in their own colours | 2 (three) | 5 (seven) | `ThemeContrastTest`, screenshots |
| 14 | Words can be told apart by colour or underline | 0 | 5 | screenshots |
| 15 | One tap on one word of any lesson line explains it | 0 | 5 | `WordSplitterTest`, `WordsAndIslandsTest` |
| 16 | A word can be saved to a Words island, another island or a new one | 0 | 5 | `WordIslandsTest`, `WordsAndIslandsTest` |
| 17 | Islands are imported, exported and shared from the Islands tab, one or many | 2 (Backup page) | 5 | `IslandPackTest`, `WordsAndIslandsTest` |
| 18 | Settings are grouped, say their current value and show a live sample | 3 (grouped) | 5 | `tools/ui-walk.py`, screenshots |
| 19 | Display options open over the line being read | 0 | 5 | screenshots |
| 20 | The same job looks and works the same everywhere, and choices can be reset | 3 | 5 | `DesignRulesTest` |
| | **Total** | **21** | **100** | |

## Blind and low-vision use

| # | Point | Before | Now | Checked by |
|---|---|---|---|---|
| 1 | Every icon button has a spoken name and a tooltip | 3 (names) | 5 | `DesignRulesTest`, `AccessibilityTest` |
| 2 | Touch targets are 48dp or more | 4 (read from the code) | 5 | `AccessibilityTest` |
| 3 | Text has a contrast of 6:1 or more in every theme | 5 | 5 | `ThemeContrastTest` |
| 4 | Controls, menus, dialogs and sheets have an edge of 3:1 or more | 3 (controls) | 5 | `ThemeContrastTest`, `DesignRulesTest` |
| 5 | Every screen works at 200% text, in portrait and landscape | 2 (landscape left one line, Practice did not scroll) | 5 | `LargestTextTest`, screenshots |
| 6 | High-contrast themes | 0 | 5 (three) | `ThemeContrastTest` |
| 7 | Fonts made for legibility, in Japanese and English | 0 | 5 | screenshots |
| 8 | Bold text | 0 | 5 | screenshots |
| 9 | Values change without a drag, one step at a time, and are spoken | 3 (choices, no sliders) | 5 | `DesignRulesTest`, `AccessibilityTest` |
| 10 | Headings to jump between | 3 | 5 | `AccessibilityTest`, code review |
| 11 | Roles and states: tab, switch, choice, selected, disabled | 5 | 5 | `AccessibilityTest`, code review |
| 12 | Words can be looked up and saved with a screen reader | 0 | 5 | `WordsAndIslandsTest` |
| 13 | Results, errors and new values are announced | 4 | 5 | code review |
| 14 | Japanese carries a language tag, so a Japanese voice reads it | 0 (style only, which TalkBack ignores) | 5 | `WordsAndIslandsTest` reads it as TalkBack does |
| 15 | Colour is never the only sign | 5 | 5 | code review, screenshots |
| 16 | Nothing needs a gesture that has no button | 5 | 5 | code review |
| 17 | A card is read as one item, and each action in it is still reachable | 4 | 5 | `AccessibilityTest`, code review |
| 18 | The app has no motion of its own and follows Android's "Remove animations" | 5 | 5 | code review |
| 19 | A keyboard, switch or remote reaches everything, with a ring that is easy to see | 2 (faint tint) | 5 | keyboard run and screenshots |
| 20 | Automated accessibility checks cover the tabs, study tools, settings and every theme | 0 | 5 | `AccessibilityTest` |
| | **Total** | **53** | **100** | |

## Known limits

These do not cost marks above, because no point promises them, but they are the next things to do:

- Testing by blind and low-vision learners, with TalkBack and with Android's magnifier.
- Words in exam questions and in the Japanese names of islands cannot be tapped.
- Tab alone traverses the island list first. Ctrl+Tab and Ctrl+Shift+Tab switch main tabs
  directly. Ctrl+F opens search from Islands.
- Words are cut by a dictionary, not by a person (see `KNOWN-GAPS.md`).
