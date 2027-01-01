# The first five minutes

**Shima Sanpo for Android · 30 December 2026**

[Design brief](../../DESIGN.md) · [Design memory](DESIGN-MEMORY.md) · [22-app review](DESIGN-REVIEW.md) · [Motion study](DESIGN-MOTION.md)

A learner who knows how to say *Spanish* should be able to try a Spanish lesson. Knowing its language code should be optional.

<img src="images/library-before.webp" width="240" alt="Before, two empty language fields with Create as the primary action and a globe beside a separate French switch"> <img src="images/library-first.webp" width="240" alt="After, an otter on a paper boat above Choose a language, English meanings and a full-width Find courses action">

Both captures start on an Android 17 emulator at 1080 × 2400 with an empty library, English menus and default text size. The left shows [398081c](https://github.com/elgansayer/shima-sanpo/commit/398081c3b1a697c4d283bdfc2d0e50e065c13549). The right shows the revised library. These are device screenshots. The project stores smaller WebP copies.

## What we missed

The [new library](https://github.com/elgansayer/shima-sanpo/pull/45) changed the first screen during the motion work. Our Japanese test course was already installed. That gave us a real bookmark to animate and skipped the first decision almost every new learner would face.

[The previous screen](https://github.com/elgansayer/shima-sanpo/blob/398081c3b1a697c4d283bdfc2d0e50e065c13549/android/app/src/main/java/com/elgansayer/shimasanpo/StudyHome.kt) put Create first. Two empty fields expected language codes. Find courses stayed hidden until a learner entered a study language. The globe and the adjacent French shortcut looked like two more language choices. Someone hoping to *take* a lesson had to understand how to *make* one.

The new layout gives the open state of the library a job. With nothing installed, Find courses is visible from the start. With a matching island, the primary action opens it by name. The boat marks the saved line. Picking a different language filters the library, and All languages returns to the full list. The extended Japanese experience keeps its own tabs and player.

## What to keep and what it costs

| Decision | What the learner gets | Cost or boundary |
|---|---|---|
| One globe with the current menu language | The app language can change without changing either study language. At large text sizes the globe retains its spoken name and state. | The old direct French shortcut takes one more tap. Menus support 25 languages. The extended Japanese course still has English controls. |
| Search by familiar names | A learner can type *francais* to find Français. Personal material accepts tags such as `es-MX` and `zh-Hant`. Interface choices only include translated menus. | Knowing an exact code can still be quicker. Keep code search. A syntactically valid tag does not guarantee a course or a local voice. |
| Make the first download explicit | After Find courses, courses with the selected meaning come first. **English +24** and the file size fit on a line. The download dialog exposes the remaining languages and warns about a missing translation. | The extra confirmation protects the choice to use data. Picking a language in the library makes no network request. Choosing a language after pressing Find courses completes that search. |
| One phrase and an optional meaning | New authors get named fields, language hints for the keyboard and a reachable Save action. A paste containing list delimiters exposes the list before Save. | Keep Edit as list for experienced authors. The source format uses the first vertical bar as its separator. An island accepts up to 5,000 nonblank lines. |
| Move removal into the course menu | Delete requires confirmation with the name of the affected content. Cancel keeps the course. | Removing a download takes two extra taps. Personal islands do not get a download deletion action. |

<img src="images/library-courses.webp" width="206" alt="Three Spanish courses ordered by support for English, with the language count and size on each row"> <img src="images/library-create.webp" width="206" alt="Spanish and French phrase fields with Save fully visible above the Android 8 keyboard">

The public [course catalog](https://elgansayer.github.io/shima-courses/catalog.json) had 52 entries at inspection. A real course offered 25 translation languages. With all names printed on every card, one row took six lines of small text before its size. A short test fixture hid that problem. Keep one test with a long list and one with no match.

## Follow the sentence

<img src="images/library-reader.webp" width="210" alt="Muchas gracias above Merci beaucoup with the boat and line slider at two of three"> <img src="images/library-word.webp" width="210" alt="The word sheet shows gracias paired with Merci, a word selector, Close and Listen in Spanish">

In *Saludos*, set meanings to French. The second Spanish line reads *Muchas gracias.* The French is *Merci beaucoup.* The word order reverses. Tap **gracias** to see **Merci**, then step back to **Muchas** and **beaucoup**. The leftmost stop returns to the full sentence. Use the pack’s aligned text ranges. Display spacing, separators and spoken highlights must leave those offsets alone.

The first accessibility run reported four unnamed controls in a one-line example. The underlying text was present. The clickable overlays lacked names in the test tree. The reader now exposes one named action with the unmodified sentence and a minimum 48dp target. Direct word links still work by touch and keyboard. The selector inside the sheet makes every aligned pair available without tapping a small word. See [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics) and [merging and clearing](https://developer.android.com/develop/ui/compose/accessibility/merging-clearing).

Use a slider for position and real speed presets. Keep Previous and Next beside Listen. Commit a seek on release. A paused reader stays quiet. A single line needs no position slider. Keep the speed control compact until requested. The text and the button actions change immediately. The boat can finish its movement afterwards.

Keep one draft and one keyboard when a tool opens. A 12dp step over 216ms distinguishes the picker, course list or editor from its parent. Mirror the direction in right-to-left layouts and reverse it on Back. Keep the new view at reading contrast throughout. The library and reader already share the bay, so opening a lesson can keep that picture in place.

## Four checks worth repeating

<img src="images/library-offline.webp" width="158" alt="A failed search offers Try again and Create"> <img src="images/library-empty.webp" width="158" alt="A successful Finnish search with no courses offers Create"> <img src="images/library-rtl.webp" width="158" alt="Arabic interface with 180 percent system text and stacked actions"> <img src="images/library-night.webp" width="158" alt="Arabic menus in the night palette">

1. **Separate failure from absence.** An airplane-mode search offered Try again. After reconnecting, retry found Spanish courses. A successful Finnish search had no results. Create opened with Finnish selected. A failed refresh keeps matching cached choices accessible. Downloading still requires a connection.
2. **Use a real keyboard.** The English keyboard previously corrected the Spanish example. Disable autocorrect for authored text and request the field’s language. The keyboard decides whether to honour that hint. Check Save while the keyboard is open and with a short viewport.
3. **Interrupt an answer.** A density change originally returned to the library, even though the line was bookmarked. Now save an island identifier and the reader’s view state. Load content from disk. Recreate the activity while editing and after Reveal. Unsaved drafts survive configuration changes in memory. A killed process can still lose a draft.
4. **Try the other direction.** Switch to Arabic at 180% system text and then check night mode. Keep the reading order, arrows and controls aligned to the interface. Keep the painting intact. Check that changing menus preserves the translation language.

### The last field can still be lost

An Android 8 run saved *¡Hola!* with no French translation. The draft object survived recreation. A temporary test recorded the typed value before recreation and compared the same draft and the visible field afterwards. With a French menu and a fresh form each time, **2 of 24** attempts lost the last edit on Android 8. A simpler English-language loop had passed all 24. The next import test expected English and saw French because the first test had stopped halfway through.

Keep [Compose’s editing state](https://developer.android.com/develop/ui/compose/text/migrate-state-based) in the draft for the title, each phrase and the list. The editor and Save now read the same buffer. Repeating the French exercise after the change preserved all 24 edits on Android 8 and all 24 on Android 17. The permanent test recreates immediately after the last edit, checks both fields before saving, then reopens the saved island. It restores the previous library preferences even when an assertion fails. This exercise covers activity recreation. Process death is a separate case.

## How to build on it

- [StudyHome](../app/src/main/java/com/elgansayer/shimasanpo/StudyHome.kt) owns the selected island and Back. [LibraryLanding](../app/src/main/java/com/elgansayer/shimasanpo/LibraryLanding.kt) and [LibraryLanguages](../app/src/main/java/com/elgansayer/shimasanpo/LibraryLanguages.kt) decide what to offer.
- [IslandEditor](../app/src/main/java/com/elgansayer/shimasanpo/IslandEditor.kt) owns the draft. [StudyReader](../app/src/main/java/com/elgansayer/shimasanpo/StudyReader.kt), [StudyTransport](../app/src/main/java/com/elgansayer/shimasanpo/StudyTransport.kt) and [LineText](../app/src/main/java/com/elgansayer/shimasanpo/ui/words/LineText.kt) connect the sentence to the controls.
- A new install uses the device language for meanings and, where available, menu labels. An explicit choice persists. The [base module](../app/build.gradle.kts) ships the menu resources together so the picker also works offline. Android documents [language splits](https://developer.android.com/guide/app-bundle/configure-base) separately from [system-wide app language settings](https://developer.android.com/guide/topics/resources/app-languages). Keep the distinction clear before advertising the entire app as translated.
- [Draft tests](../app/src/test/java/com/elgansayer/shimasanpo/IslandDraftTest.kt), [control tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/LibraryControlsTest.kt), [recreation test](../app/src/androidTest/java/com/elgansayer/shimasanpo/StudyHomeTest.kt) and [accessibility checks](../app/src/androidTest/java/com/elgansayer/shimasanpo/AccessibilityTest.kt) cover different failure modes. The network checks above were manual on isolated emulators.

## How to do better next time

Put the empty installation beside the prepared demo before the first critique. Test the longest real course and the shortest personal phrase. Ask new learners to find one lesson, change their translation without changing menus, then get back to a word after an interruption. Observe the first hesitation and count wrong turns before explaining anything. Compare the same tasks with a screen reader on a physical phone.

The examples show that these paths work on emulators. They do not establish whether a beginner understands *island*, whether the word slider is obvious, whether every translated label sounds natural or how comfortable the movement feels on a walk. Native-speaker review and observed use on real devices remain open.
