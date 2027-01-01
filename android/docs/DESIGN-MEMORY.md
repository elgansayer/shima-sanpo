# Shima Sanpo design memory

**29 December 2026 · Android · Initial redesign from [73f99fb](https://github.com/elgansayer/shima-sanpo/commit/73f99fb) to [6186f9e](https://github.com/elgansayer/shima-sanpo/commit/6186f9eb8fa9cb0e7cec0199f69aecbe4e1159f0)**

The [follow-up motion study](DESIGN-MOTION.md) builds on that design, starting from [478e46e](https://github.com/elgansayer/shima-sanpo/commit/478e46e322b7c0b08cdd83b12322dfe8408031f2). It includes Android recordings, the animation references and a separate test record.

The [library study](DESIGN-LIBRARY.md) covers a change to the front door. The extended Japanese course used in the first comparison is now one path through a multilingual app. Test the empty installation too.

A person leaves home with one hand free. They want to hear the next Japanese sentence, check a word they missed and get back to the same walk. If a change makes that sequence harder, the new screen needs another look.

<img src="images/walk-before.png" width="180" alt="Earlier home with the current lesson in three places"> <img src="images/walk-home.png" width="180" alt="Revised home with a single illustrated conversation and Start listening"> <img src="images/walk-night.png" width="180" alt="The same action in the night palette"> <img src="images/walk-player.png" width="180" alt="The player gives the sentence room above the transport controls">

## Where to start next time

| What you want to do | Open this |
|---|---|
| Design a new Shima Sanpo screen | [DESIGN.md](../../DESIGN.md) has the current tokens, behaviours and voice. [The component guide](DESIGN-SYSTEM.md) explains the Compose conventions. |
| Understand why a choice changed | Read the decisions below and the [original code review](DESIGN-REVIEW.md#what-was-getting-in-the-way) with links to the implementation. |
| Revisit the evidence behind an idea | [All 22 app observations and sources](DESIGN-REVIEW.md#what-the-comparison-covered), [the first screen measurements](DESIGN-REVIEW.md#what-changed-on-one-phone) and [the final checks](#what-we-tested-and-what-we-still-do-not-know). |
| Build on the animation work | [The motion study](DESIGN-MOTION.md) follows the same boat from Welcome into Player, with sources, intermediate frames, failed attempts and checks. |
| Improve the first five minutes | [Library before and after](DESIGN-LIBRARY.md), including course selection, writing a lesson, recovery and the cost of each choice. |
| Create another illustration | [Art direction, exact prompts, crop sizes and motion](DESIGN-ART.md). |
| Adapt the approach to a different product | [Field guide](../../skills/shima-design/references/field-guide.md), [case notes](../../skills/shima-design/references/case-notes.md) and [copyable briefs and templates](../../skills/shima-design/references/templates.md). |

## The brief we were answering

The owner felt that the app still looked complicated despite its capabilities. They asked for a code and UI critique, research into leading language apps, simpler use, sliders wherever they made sense, brighter colour and cute animation. “Really powerful” and “easy and simple” were equally important. An award was the creative ambition. The session produced a design and test evidence, with no award claim.

We made several judgements about how to interpret that brief.

- **Start with hearing a sentence.** The name means “island walk”. The default guided routine gives Japanese, meaning, a chance to answer and Japanese again. A learner can judge the idea from one example before understanding levels, speech engines or practice settings.
- **Measure the cost of a detour.** A person may look up a word, answer a question, rotate the phone, pause for traffic or put it away. Finding the same place again is part of simplicity.
- **Protect low-vision use.** The repository already had strong contrast, script-specific sizing and accessible controls. Preserve those capabilities while making them easier to reach. The [historical checklist](UX-SCORE.md) describes feature coverage. A perfect checklist can coexist with a confusing first screen.
- **Make warmth useful.** An adult learner can enjoy a small travelling companion. Our hypothesis was that a recognisable marker of progress would suit an audio app better than constant movement. We have yet to ask learners whether it feels delightful, distracting or too young.
- **Keep the scope explicit.** The native Android app was the visual target. The version 8 website stayed the reference. Its exchange of personal island colours was corrected. Shared course content, the production launcher and public store listing stayed as they were.

## What the research could tell us

We examined 131 public screenshots across 22 Android app listings. We used two worldwide top tens, [downloads from 1 January to 3 December 2025](https://www.statista.com/statistics/1239522/top-language-learning-apps-downloads/) and [revenue from 1 January to 17 June 2026](https://www.statista.com/statistics/1239610/top-language-learning-apps-by-revenue/). Eight overlapped. That gave 12 distinct products and room for ten specialist comparisons.

| Selection | Products |
|---|---|
| Both lists | Duolingo, Learna, HelloTalk, Praktika, Speak, Loora, Busuu, Babbel |
| In the download list only | English Seekho, ELSA |
| In the revenue list only | Pimsleur, Epop |
| Added for short practice, listening, Japanese or review | Drops, Rosetta Stone, Memrise, Seekho, LingoDeer, Satori Reader, Bunpro, renshuu, HeyJapan, AnkiDroid |

English Seekho and Seekho have different listings. [The research table](DESIGN-REVIEW.md#what-the-comparison-covered) preserves each link, visible pattern and its application. [The case notes](../../skills/shima-design/references/case-notes.md) group the apps by design question and give a way to challenge each inference.

Four questions changed the design.

1. **What should I do now?** [Duolingo’s account of its path](https://blog.duolingo.com/new-duolingo-home-screen-design/) describes uncertainty over what to practise. [Busuu’s study plan](https://help.busuu.com/hc/en-gb/articles/16097312171153-What-s-a-Study-Plan-How-do-I-make-one) relates a schedule to a longer goal. Here a walk starts immediately. Planning stays available in Progress.
2. **What deserves attention during practice?** [Pimsleur](https://www.pimsleur.com/pimsleur-faq/) separates different kinds of listening and practice. [Drops](https://support.languagedrops.com/hc/en-us/articles/19825297946259-How-to-Review-Learned-Words-in-the-Drops-App) gives review its own entry point. We put the current line and actions used repeatedly in view. Editing a timer or a routine happens on request.
3. **How do I get back?** [Satori Reader](https://satorireader.com/how-it-works) keeps word lookup close to the reading. We took that further for audio by keeping a reading location separate from the listening position.
4. **When does animation help?** [Apple’s story about CapWords](https://developer.apple.com/articles/capwords/) connects a playful visual action with something the learner has just done. We used the boat to show a position and the star to recognise completion. CapWords was a design article outside the 22-app count.

Promotional screens show presentation in a particular version and region. We did not independently use all 22 products, count taps through their live flows or measure their learners. Popularity cannot identify the cause of ease. A future comparison should record each platform, date, locale, build and task and include hands-on attempts where possible.

## Decisions that held the design together

### 1. Put the invitation before the machinery

The original welcome prioritised voice names. On one phone the greeting was almost at the bottom and the way in was below it. The new welcome lets someone hear the greeting or start while voice checks run. A changing check result should never move a target under a finger.

If the first listen fails, keep **Read island** and **Audio help** within reach. An unavailable engine should leave the course useful. We disabled speech, opened the first sentence, restored the engine and retried. The greeting itself exposed a deeper issue. It paused an idle player, so a new learner could see **Resume audio** before starting. We changed when the player pauses, then tested the actual greeting route.

### 2. Give each action a distinct destination

The same conversation appeared as a card, list row and mini player. Removing two copies simplified the choice and freed room for another conversation. A plain list would still leave someone to find their place. The postcard gives the current conversation a home.

| Moment | What the learner gets | Why |
|---|---|---|
| First usable visit | **Start listening**, with the title opening the lines | Listening and reading have different intentions. |
| A real pause | **Resume audio**, with a short phrase if English is visible | Recognise the bookmark without a spoiler in hidden-English practice. |
| Already playing | **Open player** | Opening the controls should leave the active route running. |
| The postcard scrolls away | A compact player during the walk | Keep access without showing the same action twice. Reselect Islands to return to the top. |
| A timed stop | **Walk complete** and the next line ready | A finished session and an exhausted playlist are different conditions. |

The remaining cost is discoverability. Search moved behind one tap. The lesson title and audio button can still be mistaken for each other. The names “Meeting your neighbours” and “Meet the neighbours” are distinct lessons with similar titles. We kept the shared content intact.

### 3. Let people choose how much control to use

In the original paused player, six timer choices competed with every sentence. The new timer takes one row. Choose five to sixty minutes in five-minute steps or the end of the island. Opening the sheet commits nothing. Confirming from an idle home starts the walk. A time limit waits for the current sentence to finish. A force-stop drops the temporary timer and keeps the bookmark.

The price is one more tap to change a timer while listening. A daily goal has a different lifetime. It measures the day, including work beyond a goal. A person can take a five-minute walk without changing their practice target. We moved totals and breakdowns behind today and the week.

| Choice | Behaviour | Reason and boundary |
|---|---|---|
| Type size and spacing | Live samples for size, stepped choices for spacing | Let people judge the result on a real sentence. Keep the sample in view. |
| Position, repeat count, answer time and speed | Show actual units with precise steps. Commit seeking on release. | Drag for distance and tap for precision. Scrubbing while paused stays paused. |
| Guided section | Show the actual line range. The last stop is **Your turn**. | Move once on release and keep the walk untouched. Recalculate draft bounds for a shorter list. |
| Vocabulary page | Show a starting word during selection and wait for **Show page**. | A page number alone gives little clue about its contents. Adjacent pages remain one tap away. |
| Goal, session size, reminders or cache | Use supported preset values and preserve valid restored values. | Ordered values can be uneven. A three-stop goal hides alternatives, which merits another comparison. |
| Voice, level, writing system or exercise | Labelled choices. Two states can use a switch. | A learner may need to compare names or see both choices immediately. |

[The slider review](DESIGN-REVIEW.md#where-sliders-help) links Android and W3C guidance. Haptics mark a user’s step where supported. Give every drag a tap alternative. Check keyboard operation and spoken units as separate paths. In Repeat, the **Just listen** shortcut temporarily reduces plays and hides speaking tasks without asking someone to reconfigure each setting.

### 4. Preserve three different places

There is a **spoken line** on a saved route, a **visible line** reached through a detour and a **course section** chosen for study. Carelessly synchronising them caused several different kinds of confusion.

- Search spans levels. When both islands and sentences match, separate the results. Open the exact sentence and restore the query and list position on Back. Favourites, vocabulary and kanji examples use the same principle. Keep hidden English hidden until requested.
- Manual movement to another line in Player or Repeat returns the reading area to its top. Earlier it could start 330 pixels into the new sentence. When the audio advances automatically, leave a person’s reading scroll alone.
- A course starts the requested activity at the selected section. Previously several exercise buttons opened the same list. A mapped review should start there and return there. A normal recall round can shuffle. Course cards should begin with the requested material.
- Keep **Study** as a destination. Inside an island, use **Lines**, **Repeat**, **Cards**, **Quiz** and **Patterns**. Summary filters in Vocabulary and Kanji show what is active without crowding out the first result. Offer exact matches early.

A final check of the optimised preview caught **Continue N5** on a clean install. Both the Study card and the lesson now use the same section formatter. The sequence below is a useful regression test. Start fresh, move one stop, tap Study and reopen. Ken’s question should be first and the listening bookmark should still be on line 1.

<img src="images/study-first.png" width="200" alt="First visit to Study showing N5, Lines 1–2"> <img src="images/study-return.png" width="200" alt="Returning to Study shows the chosen Lines 3–4"> <img src="images/study-reopen.png" width="200" alt="Reopening Course journey reveals the selected section beginning with Ken’s question">

### 5. Make a result last long enough to understand

A correct answer can shrink a live due list. When that list also defined the current round, the result could disappear. Capture the round’s sentence IDs, keep the selected answer through recreation and let the learner choose **Next**. Keep a complete sentence near **Listen again**. Finish with an explicit result and a way to retry only missed material.

A separate start for a review round costs a regular learner a tap. It lets someone coming for Favourites get there without starting a quiz. Check both intentions. A practice size preference must never quietly shorten the round just promised.

### 6. Put colour and movement where they teach something

The quiet reading area and the bright bay serve different purposes. Strong text on a solid surface protects the sentence. Colour helps a learner spot a level, a link or an action. Pair the colour with a label or selected mark. Reserve the biggest visual response for a real achievement.

Separate artwork layers let the boat follow progress without moving a word of Japanese. A reading pose works for quiet time. A star belongs at the end of a walk, round or goal. At large text sizes artwork can shrink, move or disappear. A still frame and text must tell the same story. [The art record](DESIGN-ART.md) includes the five original prompts and the actual resource sizes.

On a short screen, play controls should leave enough height for the sentence. On tablets, centre the reading column beside the rail and keep Back and related actions close. Try touch and then the first Ctrl+Tab without a preparatory keystroke. A passing test initially missed this transition on Android 8.

### 7. Check the frames between the screens

A later review of [the animation work](DESIGN-MOTION.md) found that two good screenshots could hide a bad transition. During the original dissolve the learner briefly saw two boats. A shared picture fixed that, but a timed reveal still left the start of the lesson name under the picture on some frames. The caption now uses the actual free space beside the picture.

The first revision faded one page out over 120 ms and brought the next one in over 170 ms. It separated the headings. The owner disliked the slow fade. We went too far in turning that reaction into a rule that every page must switch instantly.

**30 December clarification.** The owner welcomes other transitions and hero animations. Keep the page at reading contrast and the next action available. Give the learner something recognisable to follow. The postcard changes shape over 288 ms, the selected tab makes a 300 ms hop and a settings detail steps in over 216 ms. A direct switch still works when the same bay and boat are already in place. These are examples to learn from. Other products need their own timing and their own reason for moving.

Ask what felt slow before shortening everything. Was it waiting to read, waiting to tap, seeing two layers of words or losing sight of an object? Here a longer picture move helped keep the horizon in view while a shorter dissolve made the learner wait for the next heading. The [side-by-side recordings](DESIGN-MOTION.md) preserve both decisions.

For a future project, try a normal-speed round trip first. Then record it at a slow speed. Stop halfway through, interrupt it with Back, change the text size and remove animations. Identify the thing that should look continuous, the text that must remain readable and the action that should work immediately. Keep the evidence from the middle of the trip.

### 8. Start once with nothing installed

An installed Japanese course let us measure real bookmarks and listening. It also skipped the library a new learner would see. The first clean run after the library landed asked for language codes. The first live download exposed a second problem. A course with 25 translations filled a card with names, while a small test fixture looked fine.

Keep two routes through verification. Start with no data, choose a real language, check the size and open one line. Start again from a real bookmark, make a detour and come back. Include a keyboard and one change of window size in both. The [library study](DESIGN-LIBRARY.md) records the resulting choices.

## What we tested and what we still do not know

### Compare equivalent states

We used synthetic learner data. On the same Android 17 emulator with available voices, standard type and a 1,080 × 2,400 display, we measured the centre of each button from the top of the window. The [original bounds](../evidence/connected-emulator-5586-design/first-visit.csv) and [counting rules](DESIGN-REVIEW.md#what-changed-on-one-phone) let someone repeat the comparison.

| Measurement | Original | Revised | What it supports |
|---|---|---|---|
| Greeting button | 94% down, 389px wide | 41% down, 912px wide | The sample moved into an earlier, larger part of the view. |
| Start learning | Below the first screen | 50% down | Starting without scrolling became possible on this configuration. |
| Exact copies of the current title on Islands | 3 | 1 | We reduced repeated destinations. |
| Enabled clickable targets on Welcome / Islands / paused Player | 6 / 18 / 21 | 4 / 17 / 17, plus a Player slider | Another island now fits. A target count alone misses the hierarchy change. |

These are layout measurements. We have no measured reduction in time to first listen, navigation errors or abandonment, and no comparison of learning outcomes.

### Keep the evidence with its build

| Revision or run | Result | How to use it |
|---|---|---|
| [#39](https://github.com/elgansayer/shima-sanpo/pull/39) and [#40](https://github.com/elgansayer/shima-sanpo/pull/40) | The listening action, on-demand timer and first sets of sliders took shape. | These explain the starting decisions. Later changes refined them. |
| Earlier development builds | 790 phone captures across 55 groups checked for integrity and indications of screen errors. Selected layouts inspected by eye. Extra tests used a 320 × 568dp phone in both orientations and tablet views. | A text reader missed some visible controls. Rendering inside a button proves fit. Comfortable reading remains a human question. |
| Earlier playback build | [An hour offline](../evidence/soak-final-design-api37/soak.log) produced 13 distinct prompt samples with the display asleep. [Seven media checks](../evidence/media-keys-design-api37.txt) passed. The five-minute timer first appeared paused at 306.83 seconds. | The timer finishes a sentence. Sampled playback cannot attest to every second of sound. |
| [#41](https://github.com/elgansayer/shima-sanpo/pull/41) | Main redesign, keyboard fixes and transfer tests. Updating an Android 8 debug install preserved Mina’s favourite and Ken’s paused line. An optional island colour had been lost in website pack export. The [Android round trip](../evidence/web-roundtrip-design-api37/android-roundtrip.txt) passed 37 checks and the website passed eight comparisons. | Test meaningful user data across boundaries. A successful import alone can conceal a changed colour or missing bookmark. |
| [#42](https://github.com/elgansayer/shima-sanpo/pull/42) | Final Study label. 361 core and 43 app tests, Android lint, 124 web and 17 server tests passed. [Android 8](../evidence/design-session-2026-12-29/Android-8.txt) ran 53 tests. [Android 17](../evidence/design-session-2026-12-29/Android-17.xml) ran 57, including four automated accessibility tests. | Both full device suites include 21 walk tests and the extended course test. Use these dated reports when asking about the final revision. |

The [motion study](DESIGN-MOTION.md) and [first-use study](DESIGN-LIBRARY.md) cover later Android changes. The table above describes the original redesign.

**Keep the failure in the record.** One earlier Android 8 emulator showed a Google Text-to-speech crash. Five subsequent first starts reached playback. On the #41 Android 17 preview the player was active at each offline sample, then Android reported a focus timeout on wake. The main thread was waiting for rendering and the render thread was in the emulator’s buffer swap. The process stopped. Two pause checks failed.

On the #42 preview each emulator completed a ten-minute offline run and seven media checks. Six further sleep, wake and touch-pause cycles on Android 17 kept the same process. [The playback record includes the failed and successful runs](../evidence/design-session-2026-12-29/Playback.txt). We could not establish the original cause. The Study label change is unrelated to rendering. Test on physical hardware before claiming reliability.

### What the demonstration means

The local review includes twelve before-and-after comparisons in two themes, ten walkthroughs, a silent 47.5-second film of real taps and a browser sample built from the first island’s 15 lines. It uses 30 recorded speech clips plus one slower version. The sample plays one line per tap. The native player continues. The film predates the last keyboard and caption changes. The Study comparison uses the final preview.

**Hear slowly** was an experiment in the browser only. One question replays at about 76% speed without changing the saved pace. [Duolingo](https://blog.duolingo.com/covering-all-the-bases-duolingos-approach-to-listening-skills/) and [Babbel](https://support.babbel.com/hc/en-us/articles/19211305815570-Speech-recognition) provided examples of temporary replay. We left the Android control set alone pending a test. The separate debug-signed **Shima Preview** uses its own data folder. It was for local inspection. There was no Play release.

## What we could have done better

### First, test the risky decision while it is cheap

We invested in broad implementation and presentation before observing a new learner. A sketch, the original capture and two alternatives for the clock would have taught us more about first use early on. The large screenshot sweep was useful for regressions. It cannot answer what a person thinks an icon means.

**The next experiment.** Give a new learner the goal “You have five minutes before you leave. Listen to Japanese until then.” Start with the same voices, lesson and screen size. Compare today’s clock with a short **Set time** label beside it. If tapping the control opens a sheet, the label should promise that. Keep the ordinary one-tap walk available in both versions.

Give each person one version first. Record the first action, what they expected, whether playback started with the intended limit, help needed and whether they understood the sentence would finish. Watch for a slower ordinary start, accidental timers and loss of room at large type. Prefer the label only if it resolves confusion without breaking the ordinary walk. The existing **First-tap** exercise can reveal initial confusion. It has no labelled-clock variant yet.

### Then, observe the return and the mistakes

| Priority | Unresolved question | Smallest next comparison | Signal to watch |
|---|---|---|---|
| High | Can someone recover from an interruption on a real walk? | Try a headset disconnect, call, screen lock and return. Use a stationary, safe setup first. Include outdoor glare, large text and TalkBack with a participant who uses it. | Wrong line, lost route, failed pause, surprising restart, unreadable label or a spoken control that obscures the lesson. |
| High | Do Islands and Study still make the same promise? | Ask for the next saved section after looking up a word. Compare today’s range with a clearer action naming the section. | Restarting a whole island, choosing the wrong similar title or losing the way back. |
| High | Are all five navigation labels comfortable at 320dp? | Compare the fitted labels with a smaller set of destinations and a labelled menu. | Reading effort, use of magnification and whether Progress or Settings becomes harder to find. |
| Medium | Did some sliders hide useful alternatives? | Compare the three-stop sentence goal with visible 2, 5 and 10 choices. Ask for the largest option using taps. | Exploratory taps, errors, spoken units, and the cost of extra width. |
| Medium | Would a temporary slow replay help? | After a missed answer, try the one-phrase experiment against changing speed in settings. | Can the learner hear the phrase and predict the speed of the next one? |
| Medium | Why must a novice type a vertical bar to save one phrase? | Prototype separate English and kana fields, an optional note and **Paste a list** for existing bulk users. | Success with the keyboard open, validation at the right field, recovery after rotation and whether bulk entry stays fast. |
| Medium | Can someone share just one island safely? | Compare current backup choices with separate **Share an island** and **Move all my progress** routes. Keep reset separate and confirmed. | Choosing the wrong scope, hesitation about private history or bringing the wrong file to another phone. |
| Medium | Does the otter help after the novelty wears off? | Compare still and moving versions over repeated sessions. Keep written progress identical. | Recognition of position, distraction, preference for reduced motion and reactions to a missed answer. |

The [learner tasks](DESIGN-REVIEW.md#what-to-test-with-learners), [device checklist](DEVICE-CHECKLIST.md) and [observation form](../../skills/shima-design/references/templates.md#run-a-first-use-check) cover different kinds of evidence. The original first-tap exercise uses a single Android screenshot and measured control bounds. It can randomise the old and revised screens for four tasks. Five-minute listening exists only in the revised flow. Never count that as a comparison with the original.

### Improve how we build and learn

1. **Research the transitions.** Use the wide comparison to select a few contrasting products. Record a real first attempt, a return and an interruption in each. Preserve observation date, device and evidence type. A screenshot can hide a dozen steps.
2. **Trace the state before changing the layout.** Draw what owns the line, draft value, queue, route and saved result. Try a greeting, a lookup, a change of course length, a last correct answer and a first shortcut after touch. These exposed errors that polished pictures concealed.
3. **Make fewer changes per comparison.** Changing the artwork, layout and copy together lets us judge the complete direction. It prevents us from attributing a gain to any one change. Use smaller comparisons for the next contested decision.
4. **Test the installed build earlier.** Repeat the important beginning, interruption and end as soon as a preview exists. Check the app after waking as well as during playback. Keep build identities with results. Prefer one fresh capture of the right state to a gallery of stale frames.
5. **Leave room for a different answer.** The request favoured sliders and cheerful colour. If a goal is easier to compare as three numbers or a still scene helps someone concentrate, preserve that evidence. Let real use change the design.

## How to resume the work

For a new session, ask the assistant to read [the current design contract](../../DESIGN.md), this record and the implementation of the one task under discussion. In Claude Code, the root [CLAUDE.md](../../CLAUDE.md) imports the contract using [Claude Code’s project imports](https://code.claude.com/docs/en/memory#import-additional-files). Other tools can read the Markdown directly. The front matter follows the [DESIGN.md format](https://github.com/google-labs-code/design.md/blob/main/docs/spec.md). The source theme and the running controls settle any disagreement with a dated snapshot.

For another app, start with the [portable method](../../skills/shima-design/SKILL.md). Replace “hearing a sentence” with the smallest meaningful outcome in that app. Replace the boat with its own evidence of progress. Identify the boundary beyond which it must forget someone’s work, especially on shared devices.

To reuse the method on another machine, copy the entire `skills/shima-design` folder to an unused `~/.agents/skills/shima-design` for [Codex](https://developers.openai.com/codex/skills/) or `~/.claude/skills/shima-design` for [Claude Code](https://code.claude.com/docs/en/skills). In a fresh session start with `$shima-design` or `/shima-design` respectively. The [starter brief](../../skills/shima-design/references/templates.md#draft-a-designmd-for-another-product) also works on its own.

We linted the root document with `@google/design.md` 0.5.0. From the project root, `designmd lint DESIGN.md` checks the format and `designmd export DESIGN.md --format css-vars` produces a subset for CSS. The `dtcg` export also includes typography. Both exports omit the motion tokens in this version. Copy the `motion` block from the YAML at the top of `DESIGN.md` for the durations and curves. Pair those values with [when to play or skip the animation](DESIGN-MOTION.md#the-journey-and-the-exceptions). Compare the actual theme and screens again after editing the document.

When a decision changes, update the current rule in `DESIGN.md` and the affected component guide. Keep this dated account intact and link a new decision with the problem, alternatives, cost, evidence, version and reason to reconsider. [The templates](../../skills/shima-design/references/templates.md) include a worked example and ready-to-use prompts.
