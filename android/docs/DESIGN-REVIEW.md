# An easier first walk

A learner opening Shima Sanpo should be able to hear a sentence right away. They can choose a duration, change the speaking speed or open a whole course when they want more control. The first task should take one tap from Islands with working voices.

See [design memory](DESIGN-MEMORY.md) for the brief, decision history, final test reports and follow-up experiments. [DESIGN.md](../../DESIGN.md) describes how to design the next screen.

## First walk

<img src="images/walk-home.png" width="230" alt="The current island with Start listening, timer and search"> <img src="images/walk-timer.png" width="230" alt="Five-minute timer with exact steps and an end-of-island option"> <img src="images/walk-player.png" width="230" alt="Player with a Japanese sentence, English meaning and line slider">

These are screenshots of the Android build on an API 37 emulator with example progress. Try the timer beside **Start listening**. Back dismisses the timer without starting anything. In the player, move the line slider while paused. The boat follows the line, and playback waits for Play.

## One sentence through a review

<img src="images/review-question.png" width="230" alt="A missing word and four choices"> <img src="images/review-feedback.png" width="230" alt="The answer, the complete sentence and Listen again"> <img src="images/review-finish.png" width="230" alt="An otter with a star on the completed review">

Choose an answer and read the entire sentence at your own pace. Play it again or move on when ready. The otter celebrates finishing the round. If you missed a question, **Review missed** lets you try just those sentences again.

The [illustration code](../app/src/main/java/com/elgansayer/shimasanpo/ui/IslandScene.kt) makes the boat move with the lesson and gives the star a short bounce. Android’s **Remove animations** setting keeps both still. The line number and the written result convey the same information.

<details>
<summary>Follow one sentence from a course section into a recall card</summary>

<img src="images/course-section.png" width="230" alt="Course journey showing lines 3 and 4"> <img src="images/course-menu.png" width="230" alt="Lesson options with Recall cards"> <img src="images/course-cards.png" width="230" alt="The first card asks Ken, are you a student?">

On a fresh install, **Study** shows “N5 · Lines 1–2” under **Course journey**. Open it and move to Lines 3–4. Tap the Study tab again. The card should now say “N5 · Lines 3–4”. Reopen the lesson. The first sentence is 「ケンさんは がくせいですか。」. Open **Lesson options → Recall cards**. The first card asks “Ken, are you a student?” The listening bookmark stays on line 1. This is a useful way to check two things at once. The section determines the exercise, and the exercise leaves the walk alone.

</details>

## What was getting in the way

This review starts from the [original Android home screen](images/walk-before.png) and the code at `73f99fb`. The visual redesign is for Android. The website also has a small change to preserve each personal island’s colour when exchanging island packs.

| Priority | What a learner could encounter | Change and place to check |
|---|---|---|
| High | Listen and repeat, cards and practice in Course journey all opened the list of lines. A review button sent the learner to look for another tab. | [Course navigation](../app/src/main/java/com/elgansayer/shimasanpo/ui/course/CourseScreen.kt) opens each exercise at the selected section. A due review starts there and returns to the map. [Interaction tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/WalkUiTest.kt) check the actual sentence, selected tab, feedback and audio bookmark. |
| High | A correct answer could shrink the live review queue. The question, feedback or final result could disappear. An island round preference could also shorten a promised review. | [Review](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/ReviewProgress.kt) keeps the chosen IDs for the round. [Practice](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/PracticePanel.kt) keeps the answer across recreation and gives the learner control of Next. |
| High | Resuming from home could rebuild a walk with the default scope. A request to resume active playback could pause it. A finished route could also leave the next one marked complete. | [The player connection](../app/src/main/java/com/elgansayer/shimasanpo/ui/AppModel.kt) resumes the loaded route. [The engine](../core/src/main/kotlin/com/elgansayer/shimasanpo/core/playback/LessonEngine.kt) checks the island and the playable range before a seek. |
| High | A failed voice preload could show Audio stopped on a first visit, even on reading screens. The welcome button could change while the learner was aiming for it. | [Welcome](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/VoicesScreen.kt) keeps Start learning available while the voices are checked. If playback fails before the first listen, the main card offers Read island and Audio help. |
| High | A current lesson, its row and the mini player repeated the same destination. New users saw Resume before they had played a line. | [Islands](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/IslandsScreen.kt) gives the current lesson one place. The title opens its lines, the filled action plays audio and the timer is optional. A returning learner gets a short preview of the saved phrase when paused, unless English is hidden. |
| High | Playing the welcome greeting sent a pause to the lesson player. Islands could then say Resume audio to someone who had never started a lesson. | [The media player](../app/src/main/java/com/elgansayer/shimasanpo/playback/LessonPlayer.kt) now checks whether the lesson is running or preparing to play before pausing it. An idle walk keeps Start listening. A finished timed walk keeps its completion message. |
| High | The timer competed with the sentence. On a short screen the player controls could push the Japanese out of view. | [Player](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/PlayerScreen.kt) pins playback below or beside the text. [The timer](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/WalkTimerSheet.kt) starts only on confirmation and waits for a line boundary. |
| Medium | A learner could lose the current walk far down a long list. On a short screen the illustration could push the first action off screen. | Tap Islands again to return to the top. [The illustration](../app/src/main/java/com/elgansayer/shimasanpo/ui/IslandScene.kt) shares the row on a landscape phone and steps out when space is tight. |
| Medium | On a tablet the text could jump from the centre of Search to the left edge of an island. Back and the lesson menu could be a screen apart. | [Headers](../app/src/main/java/com/elgansayer/shimasanpo/ui/ScreenParts.kt) and lesson tabs stay near the content. Sentences, Vocabulary and Kanji journey share the centre of the space beside the navigation rail. |
| Medium | On a 320dp phone at Android font scale 2.0, a fixed minimum font size cut the ends off Progress and Settings. The buttons still passed the reachability check. | [Navigation](../app/src/main/java/com/elgansayer/shimasanpo/ui/AppRoot.kt) measures the labels and uses the largest common size that fits. [The test](../app/src/androidTest/java/com/elgansayer/shimasanpo/LargestTextTest.kt) compares the width of each rendered label with its own button. |
| Medium | A keyboard user might have to tab through dozens of island links to switch sections. | With the [main tabs](../app/src/main/java/com/elgansayer/shimasanpo/ui/AppRoot.kt) visible, Ctrl+Tab and Ctrl+Shift+Tab switch sections directly. Ctrl+F opens search from Islands. [Android’s keyboard guidance](https://developer.android.com/develop/ui/compose/touch-input/input-compatibility-on-large-screens) covers navigation and shortcuts. |
| Medium | A long list of island names could hide a sentence hit. Opening an island required locating the sentence again. | [Search](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/IslandSearchScreen.kt) separates result types when both match. A sentence opens at the right line without moving the audio bookmark. A personal phrase can appear first. |
| Medium | Opening a favourite or a dictionary example meant finding the phrase again. Standalone Kanji examples lacked a link. | [Line links](../app/src/main/java/com/elgansayer/shimasanpo/ui/ExtraRoutes.kt) open the selected sentence from the player, Review, Vocabulary or Kanji journey. Back returns to the previous view. Looking up a line never seeks the player. When English is hidden, opening the line lets the learner reveal just that translation. |
| Medium | Two different tabs said Study. The island heading appeared twice and the last tab could look like a fragment of a word. | [Island lessons](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/IslandScreen.kt) use Lines, Repeat, Cards, Quiz and Patterns. The row scrolls when enlarged. The full title is repeated in Lines only if the header is hidden or shortened. |
| Medium | In an island, stage controls came before the first sentence. Adjusting speed, repeats and speaking time meant opening separate menus. | [Repeat](../app/src/main/java/com/elgansayer/shimasanpo/ui/lesson/StudyTab.kt) leads with a line to say and a slider for the whole island. [Study choices](../app/src/main/java/com/elgansayer/shimasanpo/ui/lesson/LessonSettings.kt) keeps the timing controls together. Just listen temporarily sets one play and hides speaking tasks. |
| Medium | With a lesson partly scrolled, moving the slider in Repeat changed the line but left the first half of the new sentence above the screen. The same thing could happen in Player. | Manual sentence changes bring the reading area back to the top. Automatic playback leaves the scroll position alone. The [walk tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/WalkUiTest.kt) scroll the reading area before moving each slider. |
| Medium | A restored course lesson could put seven section choices, four practice modes and several playback controls above the first line. | [The lesson](../app/src/main/java/com/elgansayer/shimasanpo/ui/course/CourseLesson.kt) uses one section slider with the actual line range. Lesson options hold less frequent modes. The map leads with the next island. |
| Medium | Dictionary filters and drill controls filled the first screen. Character search repeated two open filters. | [Vocabulary](../app/src/main/java/com/elgansayer/shimasanpo/ui/words/DictionaryScreen.kt) and [Kanji](../app/src/main/java/com/elgansayer/shimasanpo/ui/words/KanjiScreen.kt) show active filters in a summary. Exact matches come first. Practice choices explain what the learner will do and the Due filter only offers skills due today. |
| Medium | The dictionary could build a long menu of page numbers. At large font sizes its neighbours could squeeze the selection out of view. | The [page picker](../app/src/main/java/com/elgansayer/shimasanpo/ui/words/PageNavigator.kt) keeps adjacent pages one tap away, previews the first result as the slider moves and waits for confirmation before moving the list. |
| Medium | An island’s colour could disappear on a trip between Android and the website. The website kept the colour in a backup but left it out of an island pack. | The [pack reader and writer](../../web/src/pack.js) now carry the same optional RGB colour as Android. Importing an island a second time keeps the colour chosen on this device. [Tests](../../web/tests/pack.test.mjs) cover invalid colours, repeat imports and unchanged Anki text. |
| Medium | Progress opened with empty counts. Going past a goal could produce awkward values such as “5 of 2”. | Today and the week come first. Completed goals show the actual total. Totals, individual skills and course coverage open on request. |

## What changed on one phone

I installed the original version at `73f99fb` and this build on the same Android 17 emulator with both voices available. I cleared app data before each run and kept the display at 1,080 × 2,400 pixels with standard text. These measurements describe the first visible screen. They do not measure how quickly a person learns the controls.

| From a fresh install | Original | Current |
|---|---|---|
| Play sample | 94% down the screen, 389 px wide | 41% down, 912 px wide |
| Start learning | Below the first screen | 50% down |
| Copies of “Meeting your neighbours” on Islands | 3 | 1 |
| Timer on the paused Player | 6 choices | 1 row |
| Enabled tap targets on Welcome | 6 | 4 |
| Enabled tap targets on Islands | 18 | 17 |
| Enabled tap targets on the paused Player | 21 | 17, plus a slider |

I checked the [UI Automator bounds](../evidence/connected-emulator-5586-design/first-visit.csv) against screenshots. Positions refer to the middle of the button, measured from the top of the screen. Each count includes enabled, clickable app nodes with visible area, including navigation and links on Japanese text. A slider appears separately. For buttons without a label on the parent node, the table groups their child labels. Both players opened paused at line 1 of the same route with the same translation visible. On Islands an extra lesson fits on the first screen, so the number of clickable items falls by only one.

<details>
<summary>See the same walk at night and a lesson on a tablet</summary>

<img src="images/walk-night.png" width="194" alt="Moonlit bay and Start listening on a phone"> <img src="images/repeat-tablet.png" width="580" alt="Repeat on a tablet with the sentence and its controls side by side">

<img src="images/player-tablet.png" width="780" alt="Tablet player at night with a boat crossing the bay and playback controls beside the Japanese sentence">

The player expands the small bookmark into the full bay when there is room above the sentence and controls. The navigation rail keeps the bottom of the screen free. Opening a search result, switching lesson tabs or moving into a word list keeps the reading column centred beside the rail.

</details>

## What now takes an extra tap

From Islands with working voices, one tap starts listening. For a five-minute walk, open the timer and confirm **Listen for 5 min**. The original player offered four durations starting at ten minutes. The new timer has twelve stops in five-minute steps, plus an island boundary.

There are three trade-offs to check with learners.

- Search takes a tap to open from Islands. It focuses the search field, shows results across levels and returns to the same result after looking up a line.
- An active walker opens the sleep timer to change it. That puts one more tap between the sentence and a new stopping time. The six old timer choices no longer take up reading space on every line.
- Review shows the number due before starting a round. That adds one tap for someone who always uses the same question type. It also gives someone coming for Favourites a way in without starting a quiz.

## Where the design still asks too much

**The clock has to explain itself.** Its spoken name is “Start a timed walk”. A sighted newcomer may interpret the small icon as a reminder. In a first-use test, ask for five minutes of listening and watch the first tap. If people head to Settings or Daily goals, try a short text label beside the clock before adding a tutorial.

**Islands and Study still overlap.** The current conversation lives on Islands. The guided course lives under Study. Both can open “Meeting your neighbours”, and a course section can start halfway through it. Ask someone to continue a saved section after looking up a word. If they restart the whole island, try showing the saved section in the course link.

**Two different lessons still sound alike.** Island 1 is “Meeting your neighbours”. Island 2 is “Meet the neighbours”. The comparison counts exact copies of the first title. The island numbers and example sentences help distinguish the two, but the headings could still look like a duplicate. Ask a learner to find the second conversation from memory. If they reopen the first, give the two lessons distinct names in the shared course content.

**A slider hides its other values.** A quick drag works well for a five-minute step. The sentence goal has just three choices, 2, 5 and 10. The dots tell someone there are three stops, but they have to move the thumb or tap a step button to learn what the other two are. Ask them to find the largest sentence goal using the buttons. If they have to explore every stop, show the range beside the value.

**The smallest labels still deserve a reading test.** Five fully labelled tabs leave little horizontal room at 320 dp. Test whether someone using enlarged text can read the last two without magnification. If that fails, try fewer visible destinations with the rest in a labelled menu, and check that people still find Progress.

### After the first walk

The next two problems appear when a learner starts bringing their own material. These are findings from the code review.

- **Saving a thought still takes punctuation.** [New personal island](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/BuilderScreen.kt) asks someone typing a single sentence to separate the meaning, kana and optional note with a vertical bar or tab. That format suits a spreadsheet. On a phone, try separate fields for the first sentence. Keep **Paste a list** beside them for people bringing a whole deck. Time the first successful save with the keyboard open and check what survives a rotation.
- **A backup and an island pack travel together on screen.** [Backup](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/BackupScreen.kt) offers site and Android backups, island transfers, local recovery and a reset. Ask someone to share just one lesson with a friend, then move their entire history to a new phone. Watch for the first file type they choose. If the choices cause mistakes, put the two destinations in the labels and keep destructive actions separate.

## What the comparison covered

I examined **131 promotional screenshots across 22 Android listings**. I included all ten apps named in each of two worldwide lists, ranked by [downloads from 1 January to 3 December 2025](https://www.statista.com/statistics/1239522/top-language-learning-apps-downloads/) and [revenue from 1 January to 17 June 2026](https://www.statista.com/statistics/1239610/top-language-learning-apps-by-revenue/). The lists have eight apps in common, giving 12 distinct apps. I added ten more for Japanese, listening, spaced repetition and short lessons. English Seekho and Seekho have separate listings. The observations below describe the public screens, which can vary by region and version. They do not establish learning outcomes or completion rates.

[Duolingo’s design team](https://blog.duolingo.com/new-duolingo-home-screen-design/) describes the difficulty of choosing what to do next. That makes a good test here. A learner should be able to start a walk without understanding playlists, levels or spaced repetition. [Apple’s account of CapWords](https://developer.apple.com/articles/capwords/) offers a second test for a playful interaction. Its animation accompanies a real learning action. The boat here moves with line progress, and the star appears on a completed round or a met goal.

| App and public screens | Pattern worth borrowing | Application to Shima Sanpo |
|---|---|---|
| [Duolingo](https://play.google.com/store/apps/details?id=com.duolingo&hl=en&gl=US) | A single next lesson sits on the path. A small progress strip carries through practice. | Put one listening action at the top and let a small meter show progress. |
| [Busuu](https://play.google.com/store/apps/details?id=com.busuu.android.enc&hl=en&gl=US) | A highlighted lesson and checkpoints distinguish the immediate task from the course plan. | Lead Course journey with the next island. Keep level changes below it. |
| [Babbel](https://play.google.com/store/apps/details?id=com.babbel.mobile.android.en&hl=en&gl=US) | Short lessons are framed around situations a learner can picture. | Lead with “Meeting your neighbours”. Keep level and line number secondary. |
| [Pimsleur](https://play.google.com/store/apps/details?id=com.simonandschuster.pimsleur.unified.android&hl=en&gl=US) | The player and short response exercises give each audio task its own space. | Keep playback controls in reach and put timer editing in a sheet. |
| [Speak](https://play.google.com/store/apps/details?id=com.selabs.speak&hl=en&gl=US) | The active phrase and retry controls stay close to each other. | Place replay beside the answer, with the sentence still visible. |
| [Praktika](https://play.google.com/store/apps/details?id=ai.praktika.android&hl=en&gl=US) | One large microphone anchors the conversation beneath a character. | Make Play the easiest target to find. Keep the illustration outside the text. |
| [Loora](https://play.google.com/store/apps/details?id=com.loora.app&hl=en&gl=US) | A named conversation gives the session a starting point. Feedback has its own view. | Offer a timed walk and give it a clear finish. |
| [ELSA](https://play.google.com/store/apps/details?id=us.nobarriers.elsa&hl=en&gl=US) | Word-level highlighting precedes the more detailed pronunciation breakdown. | Show the corrected phrase first. Use a separate screen for totals. |
| [Learna](https://play.google.com/store/apps/details?id=com.codeway.aitutor&hl=en&gl=US) | Short corrections sit by the phrase in a topic-based exchange. | Show the learner’s answer next to the correction. |
| [HelloTalk](https://play.google.com/store/apps/details?id=com.hellotalk&hl=en&gl=US) | Translation and correction tools are attached to individual messages. | Put less frequent actions in the relevant sentence’s menu. |
| [English Seekho](https://play.google.com/store/apps/details?id=com.bolo.android&hl=en&gl=IN) | A clip has a clear play target. Corrections appear in the conversation. | Give a phrase its own play and replay actions. |
| [Epop](https://play.google.com/store/apps/details?id=kr.epopsoft.word&hl=en&gl=US) | Answer explanations stay tied to a particular example. | Show a usage note with the answer when one is available. |
| [Drops](https://play.google.com/store/apps/details?id=com.languagedrops.drops.international&hl=en&gl=US) | A prominent illustration gives each short choice exercise a visual anchor. | Use the otter for the start and finish, leaving Japanese unobstructed. |
| [Rosetta Stone](https://play.google.com/store/apps/details?id=air.com.rosettastone.mobile.CoursePlayer&hl=en&gl=US) | Images provide context while lesson durations help set expectations. | Use the bay as the visual home. Show the actual walk duration on its button. |
| [Memrise](https://play.google.com/store/apps/details?id=com.memrise.android.memrisecompanion&hl=en&gl=US) | One everyday expression is foregrounded in a short clip, with review available separately. | Keep the spoken line central and send due practice to Review. |
| [Seekho](https://play.google.com/store/apps/details?id=com.seekho.android&hl=en&gl=IN) | A recommended item helps the eye find a starting point among several shelves of clips. | Keep the recommendation. Group the wider library by task. |
| [LingoDeer](https://play.google.com/store/apps/details?id=com.lingodeer&hl=en&gl=US) | Writing and grammar explanations sit beside examples. Small characters mark progress. | Keep grammar beside the sentence and reserve larger celebrations for milestones. |
| [Satori Reader](https://play.google.com/store/apps/details?id=com.braksoftware.SatoriReader&hl=en&gl=US) | Looking up a word keeps the surrounding reading in view. | Keep tap-to-lookup and take a search result straight to its line. |
| [Bunpro](https://play.google.com/store/apps/details?id=bunpro.jp.bunpro_srs&hl=en&gl=US) | Short audio controls appear with worked grammar examples. | Keep Japanese and English audio next to the example. |
| [renshuu](https://play.google.com/store/apps/details?id=com.renshuu.renshuu_org&hl=en&gl=US) | A small character reacts to practice and the writing task shows local progress. | Use brief feedback when a goal is reached and a text label for every status. |
| [HeyJapan](https://play.google.com/store/apps/details?id=com.eup.heyjapan&hl=en&gl=US) | Practice concentrates on one character or phrase at a time before review. | Lead Kanji journey with one readable character and a small set. |
| [AnkiDroid](https://play.google.com/store/apps/details?id=com.ichi2.anki&hl=en&gl=US) | A review and its next interval take priority over detailed statistics. | Keep the current review stable while the due list updates in the background. |

### How the patterns work together

- **Give beginning and returning learners different cues.** A first visit needs a sample and a way in. A returning learner needs to recognise their place. [Satori Reader](https://satorireader.com/how-it-works) lets readers look up words inside the story. Keeping that context here means opening a search hit on its sentence without changing the audio bookmark.
- **Give each control a moment.** [Pimsleur](https://www.pimsleur.com/pimsleur-faq/) separates audio lessons, practice and speaking activities. [Drops](https://support.languagedrops.com/hc/en-us/articles/19825297946259-How-to-Review-Learned-Words-in-the-Drops-App) collects several ways to review under Explore. During a walk, Play, the line position and replay are useful repeatedly. A timer is usually set once. Its six old choices now take one row and an extra tap to open.
- **Separate today's intention from long-term planning.** [Busuu's study plan](https://help.busuu.com/hc/en-gb/articles/16097312171153-What-s-a-Study-Plan-How-do-I-make-one) connects a schedule to a longer goal. Here a five-minute timer affects this walk. A daily goal affects how Progress reports the day. Changing one should leave the other alone.

## Where sliders help

| What the learner wants | What to try | What a step means |
|---|---|---|
| Finish on time | Open the clock beside Start listening. | Five minutes, from 5 to 60. The separate island option follows the lesson. Closing the sheet cancels a pending change. |
| Get to a particular line | Drag in Player or Repeat, or use the previous and next buttons. | One sentence. A paused player stays paused. The thumb shows the pending position while the finger is down. |
| Practise a different part | Choose a section in Course journey. | The next group of lines. The range appears beside the slider. Moving it leaves the listening bookmark in place. |
| Leave more time to answer | Try Playback routine, then Study choices in Repeat. | A percentage for speaking speed, a count for repeats or a duration in seconds. Once and Twice are both visible when those are the only options. |
| Find a word in a long list | Tap the page number under Vocabulary. | One page. The first entry changes in the preview. **Show page** confirms the jump. |
| Make a line easier to read | Try Text and size, then Japanese. | One size or spacing setting. Read the sample as you adjust it. |
| Keep a daily habit | Open Edit daily goals in Progress. | The next supported target. The sentence and minute goals are independent of the timer for this walk. |

[Android’s slider guidance](https://developer.android.com/develop/ui/compose/components/slider) describes a range with an optional set of discrete stops. A duration, gap, position or size has an order. A voice, question type or script usually has a name the learner needs to compare. Those remain labelled choices. [W3C’s guidance for touch assistance](https://www.w3.org/WAI/ARIA/apg/patterns/slider/) flags the difficulty of gesture-only controls. The [guidance on dragging](https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html) makes another useful distinction. Keyboard access alone cannot help a learner who needs a tap alternative on a phone. Every slider here also has step actions. Playback uses Previous line and Next line. The displayed value and spoken description use the underlying unit.

A drag across several sections should move the preview immediately and change the lesson once, on release. A keyboard arrow should advance one stop. The [interaction tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/SliderInteractionTest.kt) exercise both, along with switching to a shorter list of stops. [Android's haptic feedback](https://developer.android.com/reference/kotlin/androidx/compose/ui/hapticfeedback/HapticFeedbackType) can mark a new stop on supporting phones. Automatic playback changes stay silent.

### When one tap might be better

Suppose someone follows the conversation until one unfamiliar phrase goes by. [Duolingo](https://blog.duolingo.com/covering-all-the-bases-duolingos-approach-to-listening-skills/) offers a slower replay in listening exercises. [Babbel](https://support.babbel.com/hc/en-us/articles/19211305815570-Speech-recognition) places the same option beside the audio in some speaking exercises. Neither task asks the learner to pick a percentage first.

Shima Sanpo’s **Replay line** repeats at the chosen pace. Its speed slider is useful for setting the pace of a walk. It is cumbersome if the learner wants only the tricky line to slow down. Before adding a permanent button to the player, try **Hear slowly** beside a missed answer. Check whether people can replay that phrase and expect the next one at their normal speed. This is a design proposal.

## What I verified

The [instrumented tests](../evidence/connected-emulator-5586-design/TEST-ShimaSanpo-api37.xml) cover the first walk, timers, shortcuts, bookmarks, course exercises, feedback and the reading controls. All 57 tests passed on Android 17, including four automated accessibility checks. All 53 eligible tests passed on [Android 8](../evidence/connected-emulator-5584-design/instrumentation.txt). I repeated the three largest-text checks at 320 × 568 dp and 568 × 320 dp with Android and app text each set to 200%. Each tab label fit inside its button. The font can still be small enough to need a low-vision test.

In a five-minute screen-off test the app finished the sentence, then paused. I first observed the pause at 5:06.8. The next line was ready and a second Pause kept the completion message. The walk keeps its timer in the background. A force-stop clears the timer and keeps the line.

In the [one-hour offline test](../evidence/soak-final-design-api37/soak.log) the media session was playing at all 13 samples, with a different prompt each time, no default network and the display asleep. All seven [media controls](../evidence/media-keys-design-api37.txt) passed. That run preceded the final keyboard and Study caption changes. The [later playback record](../evidence/design-session-2026-12-29/Playback.txt) includes an Android 17 wake timeout, two failed pause checks and the successful repeats. The original cause remains open.

I checked 790 phone captures across 55 groups for dimensions, duplicate images and signs of errors. I inspected selected screens at normal and enlarged text sizes, in both orientations, on phones and tablets. I also turned off the system speech engine. **Read island** opened the first sentence. After I enabled speech, **Check again** and **Retry playback with these voices** opened the player and started the audio.

I made a personal island on the [website](../evidence/web-roundtrip-design-api37/website-export.txt), opened the backup on [Android](../evidence/web-roundtrip-design-api37/android-roundtrip.txt) and returned it to a [fresh browser](../evidence/web-roundtrip-design-api37/website-import.txt). All 37 Android checks and eight browser comparisons passed. The island colour, sentences, favourite, practice results and bookmark survived. Reopening a day later on the emulator resumed the saved sentence. I restored the clock and checked the file I started with was unchanged.

These checks used synthetic study data. The [device checklist](DEVICE-CHECKLIST.md) covers physical headsets, interruptions, touch feedback and assistive technology. The [previous UX checklist](UX-SCORE.md) records which features existed. The learner tasks below test whether people can find and use them.

## What to test with learners

1. On a clean install, hear the greeting and start a five-minute walk. Check whether the timer icon is understood without prompting.
2. Pause in the middle of an island-only walk. Find a phrase by English, kana and romaji, return to the original line and continue. Check whether the title and the player are distinguishable.
3. Change the answer time using only taps, then use the screen reader. Check that the spoken units match the learner’s expectation.
4. Miss a review answer. Rotate the phone and try the missed item again. Ask the learner what will happen next.
5. Choose lines 3–4 in Course journey. Find the cards for that section. Check whether the first sentence, lesson title and route back match expectations.
6. Ask a low-vision learner to increase Japanese size, use a black theme and complete a real walk with headphones. Include sunlight, screen-off playback, a Bluetooth disconnect and reduced motion.

Record first taps, unnecessary backtracking, help requests, missed targets and any spoken labels that obscure the sentence. Automated checks can catch regressions in layout, semantics and playback state. Direct observation is still needed to judge discoverability, comprehension and the emotional tone.
