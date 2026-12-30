# Follow the boat

**Shima Sanpo for Android · 29–30 December 2026**

Open Player. Watch the top of the postcard, then the space above the sentence. The bay takes 288 ms to tuck into the corner. The reading area stays clear and Play is available during the move.

This walkthrough uses a device with the Japanese course installed. A fresh install starts in the course library. The recording test supplies the Japanese course locally.

## Keep the horizon in view

<img src="images/postcard-frame.webp" width="760" alt="Two Android recordings four frames into opening Player. On the left the picture has already jumped to a strip. On the right the full postcard is starting to shrink and the Japanese is visible below it.">

[Watch the round trip at normal speed](images/postcard-trip.webp) · [Watch the tab marker](images/tab-hop.webp) · [Read the design memory](DESIGN-MEMORY.md)

On the left, [the previous version](https://github.com/elgansayer/shima-sanpo/commit/0c0f165d786bddacce6d567175f7cf83f7a6e211) snapped the painting down to thumbnail height, then animated the remaining distance for 180 ms. On the right, the illustration starts at the size the learner last saw. Its height changes with its width. The caption follows its edge into view, the reading card fits below and the transport stays put. Back opens the picture out again. Both versions start with fully opaque text.

The owner’s clarification changed our brief. The slow fade was the problem. A visible transition is welcome when it helps someone keep their place. We tried three ways to fit the picture into Player. Reserving its final height too early cut off the lighthouse. Reserving all the space at the start of Back left a white gap under the thumbnail. Following the picture’s actual height solved both. On tall portrait phones the two titles also share a centre line, keeping the top of the picture steady. Small windows and large type keep their space for reading.

The two recordings use a 1080 × 2400 Android 17 emulator, default text, daylight and a paused first line of *Meeting your neighbours*. The still uses frame 4, counting from zero. The Compose test clock advanced in 16 ms steps. We cropped the system bars and lower screen, sampled every 32 ms for the replays and held the resting poses. The tap targets and motion can be inspected separately. These captures cannot establish frame rate on a phone.

## Where the fade went wrong

The older study below shows the original problem and the first fix. Keep it for comparison when a navigation library or theme changes.

<img src="images/motion-frame.webp" width="680" alt="At the same instant the earlier design on the left shows two boats, overlapping headings and competing buttons. On the right a single boat sits in the Player header above the unobscured Japanese.">

[Play the comparison at normal speed](images/motion-crossing.webp) · [Watch the day and night scenes](images/motion-bay.webp) · [See the controls at half speed](images/motion-details.webp) · [Open the design memory](DESIGN-MEMORY.md)

On the left is [the original build](https://github.com/elgansayer/shima-sanpo/commit/478e46e322b7c0b08cdd83b12322dfe8408031f2). Its two complete screens dissolve over each other. The name of the conversation crosses the Japanese and a second boat arrives. On the right is the first fix. The name appears beside the picture once it has cleared the gutter.

The side-by-side captures use the same Android 17 emulator at 1080 × 2400, the light theme, default text and line 1 of *Meeting your neighbours*. The recording opens the paused player through the activity’s existing player intent. That keeps the audio phase fixed. The newer build also highlights the current Japanese phrase. The stills are sample 16, counting from zero, with the Compose clock advanced in 16 ms steps. The replay runs at normal speed with a short hold on the first and last frame. It shows what the frames contain. It cannot measure frame rate on a physical phone.

The other two replays isolate native components on a test screen. The bay shows the greeting, forward travel and a reversal by day and night. The controls show Play and Pause, a saved sentence and word, a finger dragging the line slider, a hint, a correct answer and the star. The app presents those controls in their own contexts. All three replays play once when opened.

## What to take from the motion references

The original [22-app review](DESIGN-REVIEW.md#what-the-comparison-covered) helped decide what should be visible. This pass started with [Dribbble’s app animation gallery](https://dribbble.com/tags/app-animation) and followed specific examples of navigation, touch feedback and character acting. I sampled moving shots at multiple points, looking for what stayed put, what moved and how the sequence ended. These are design examples. They provide no evidence that a learner will understand an action or retain more vocabulary.

| Study | What I saw | Decision for Shima Sanpo |
|---|---|---|
| [Joe Schettini · List to detail](https://dribbble.com/shots/11035402-Card-transition-animation-List-View-Detail-View) | A turquoise list item grows into the detail page. Its colour carries through the move. | Match the actual island by identity. A partially scrolled or unrelated image gets no flight. |
| [James Littler · Music Player](https://dribbble.com/shots/4600830-Music-Player) | Album art changes size and angle while it takes on a different role. | Let the panoramic bay become the compact player picture. Keep the horizon level. |
| [Farhad Ahmed · Animated tab bar](https://dribbble.com/shots/27706094-Animated-Tab-Bar-UI-Modern-Mobile-Navigation) | The designer describes expanding the selected icon to include its label. | Keep all five names visible for a learner. Change the shape behind the selected icon and leave each touch target in place. |
| [Nixtio · Animated quiz cards](https://dribbble.com/shots/27445267-Mobile-Learning-App-UI-with-Animated-Quiz-Cards) | The pictured subject changes while the surrounding controls remain recognisable. | Anchor transport below the reading area. Remove answered choices immediately. Never slide Japanese across a moving deck. |
| [Emote · Smart Home Control](https://dribbble.com/shots/27295104-Smart-Home-Control-App) | The effect of a slider change is visible inside the control. | Open the ring under the fingertip. Give keyboard focus a visible outline. Keep the track and its stops fixed. |
| [Aaron Iker · Play and Pause](https://dribbble.com/shots/8826937-Play-Pause-Button) | The symbol changes in the same action area. | Split one triangle into two bars. A second tap works while the shape is changing. |
| [Nexux Lab · Plant Health Assistant](https://dribbble.com/shots/27753300-AI-Plant-Health-Assistant-Smart-Plant-Monitoring-App) | The landscape recedes as the interface moves to a particular metric. | Let the scenery contract when the sentence needs the space. Keep text on solid surfaces. |
| [Manu · Reading animation](https://dribbble.com/shots/26809687-Genie-Monkey-reading-animation) and [Anush Barse · Hello Fox](https://dribbble.com/shots/27424121-02-Hello-Fox-Animation-Rive-Character-for-Mobile-Apps) | A blink or a small greeting can carry the character’s personality. | Use a short bob, a glint in the lighthouse and a reflected sparkle. Let the otter read quietly while someone thinks. |
| [Selman Taş · Parla](https://dribbble.com/shots/27910203-Parla-Language-App-UI-with-a-Rive-Mascot) and [Raivu Motion Lab · Book learning mascot](https://dribbble.com/shots/27827211-Book-learning-mascot) | The character takes different roles during conversation, reading and success. | Keep three distinct poses. The star belongs to a real finish. An individual answer gets a much smaller response. |
| [Mahda Motion · Interactive translator](https://dribbble.com/shots/27798847-Monkey-Translator-Interactive-Rive-Mascot) | Small changes to the speech bubbles draw attention to the current language. | Keep the explicit playback phase and language labels. Adding moving bubbles beside a learner’s sentence would split attention. |

The artwork is original to this app. The study borrows interaction ideas. The paintings, character and generation prompts are in [Art direction](DESIGN-ART.md).

## The journey and the exceptions

1. **Meet the learner.** The otter sails in. A light catches in the lantern room, then on the water. Both settle. The invitation to start is already available.
2. **Start learning.** Welcome and Your islands already put the painting at the top. Switch directly, with the same resting boat. Remember whether the learner saw the greeting on Welcome. A second tap can open Player straight away.
3. **Start listening.** The home postcard and the visible player scene match on the current island ID. Only the picture moves into the overlay. The foreground boat and background have independent geometry, so a 3:1 view can become a narrow inset without stretching the character.
4. **Change lines.** Move to the real committed position and leave a brief wake in the direction of travel. A paused walk stays paused. The text remains in its reading area. The written count still works without art.
5. **Come back.** Expand toward the saved position. A partly hidden postcard stays in its scroll container. If the thumbnail is below the sentence, skip the shared move. On a small phone at large type the action can take the whole space.
6. **Review a sentence.** Mark a correct answer with a drawn tick. A missed answer lights the hint bulb and keeps the correction readable. The live region and Next action are available immediately. Reopening a saved screen restores the settled pose.
7. **Switch tabs.** The mint selection folds into a bead and hops above the intervening icons. A second tap redirects it from its current position. The rail takes the outside edge, clear of the words. Restore the selected tab directly after recreation.
8. **Open a tool.** The library picker and settings details take one short step in from the trailing side. Back reverses it. The direction follows the interface language. The library keeps a single editor and draft. When a page has no useful object or direction to follow, a direct change works.

These decisions live in [WalkMotion.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/WalkMotion.kt), [IslandScene.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/IslandScene.kt), [BoatPose.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/BoatPose.kt) and [MotionIcons.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/MotionIcons.kt). The [shared control layer](../app/src/main/java/com/elgansayer/shimasanpo/ui/Components.kt) owns the targets, names, tooltips and slider commitments.

[TabMarker.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/TabMarker.kt) draws behind Material’s real icons. [PageMotion.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/PageMotion.kt) owns the directional step and which page receives touches.

## Timing sheet

| Moment | Nominal duration | Constraint |
|---|---:|---|
| Slider grip | 140 ms | Keep a 26 dp measured thumb. Expand only the drawing. |
| Play or Pause | 180 ms | Update the accessible name and action with the player state. Retarget from the current shape. |
| Save a word or sentence | 320 ms | Fill at once. Lift the new mark once. Key by item so an already saved item stays still. |
| Open or close a settings or library tool | 216 ms | Step 12 dp within the gutter at full contrast. Reverse on Back, mirror for right-to-left menus. |
| Connect two pictures | 288 ms | Follow the measured height above the reading card. Carry the caption in beside the picture. |
| Change main tab | 300 ms | Ease the position between icon centres. Use a separate arc for the height of the hop. |
| Answer a question | 420 ms | Use a check or a lit bulb with a written answer. Avoid shaking an incorrect choice. |
| Change line | 600 ms | Tie the destination to the line and the wake to velocity. A reversal changes the side of the wake. |
| Complete a goal, walk or round | 780 ms | One arc and three glints. Keep the result visible and actionable. |
| Greet the learner | 850 ms | One controller for the boat, lantern and reflection. No idle timer. |

The [machine-readable tokens](../../DESIGN.md) include the easing curves. All durations are at normal Android animation speed. Compose follows [MotionDurationScale](https://developer.android.com/reference/kotlin/androidx/compose/ui/MotionDurationScale). With animation removed, a static pose, the written result and the current action still make sense. See [Android’s navigation guidance](https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation), [shared-element configuration](https://developer.android.com/develop/ui/compose/animation/shared-elements/customize) and the [W3C guidance on motion after an interaction](https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions.html).

## What changed during review

- **A clean start and finish hid an unreadable middle.** The first slow recording showed the duplicate greeting and stacked headings. Moving one picture fixed the duplicate. Clipping the overlay kept the corners round.
- **A fixed delay lost a race.** The title still appeared behind the picture on slower frames. An early fix waited until the picture cleared the gutter. Today the measured width positions the caption at every frame. The text enters with its own edge clear of the picture.
- **The first fix still felt slow.** [The intermediate design](https://github.com/elgansayer/shima-sanpo/commit/208a98319905fa57ad7ee1a6fb270582e4b0a842) separated the headings with a 120 ms fade out and a 170 ms fade in. It looked tidy in a frame comparison. The owner disliked the wait. We removed both fades, including the separate caption fade, switched off default navigation fades across the app and shortened the picture move from 380 to 180 ms. Test at full speed first. Slow motion is a diagnostic tool.
- **A quick second tap showed why the welcome screen should leave immediately.** Keeping Welcome around while Player opened gave the picture three possible locations. A controlled clock caught the stall. Switching directly from Welcome to Your islands removes the third participant.
- **Hiding the old page only fixed the picture.** Navigation kept the old entry above the new one on Back. Hiding its drawing and labels removed the double text. A real tap in a clock-controlled test still reached the departing detail. The page wrapper keeps that entry measured but skips placement, so only the visible page receives input.
- **The gutter matters.** A 24 dp return cut off the first letter of Settings. A 12 dp step leaves 4 dp of the usual margin. The first rail animation crossed the word Study. Moving the bead into the outer gutter kept every label clear.
- **The picture crossed the card edge.** The top of the postcard was 63 pixels lower than the Player inset on the test phone. Even a keyframe at time zero left the picture at that old position for two frames. We now measure the destination and place the picture against its top edge immediately. A test with an exaggerated difference in height checks that the pixels below the inset stay clear.
- **One of the tests was measuring the wrong thing.** A parent forced the whole image to fit the test container. The clipping test now asserts the viewport is actually 36 dp high around a 72 dp image. A separate recording scrolled the real Islands list and checked the trip back.
- **Tiny details need both themes.** On night water the first wake looked like two straight bars. Short tapered curves read more like the existing painted ripples.

## What we checked on Android

The postcard and navigation changes passed 17 focused tests on Android 8 and 17. They check the picture boundary, opacity, active touch target during Back, an interrupted hop, right-to-left placement and motion disabled. Separate recordings use the activity’s actual navigation graph. For full results, see the checks on the pull request for the revision under review.

The build before the speed adjustment passed 407 JVM tests, 61 tests on the Android 8 emulator (API 26) and 65 on the Android 17 emulator (API 37). Eight device cases exercised motion. Lint reported no issues. The temporary recording screen was absent from these runs.

On Android 8 and 17, removing the system animations left Start listening, Pause, Next line and Back usable. A separate check on Android 8 in the optimised preview went from the first line to the third and back one. The home card said *I’m Ken.* and *Line 2 of 15*. After resetting `dumpsys gfxinfo` there, Android counted zero new app frames during a five-second idle sample. That checks for continued drawing on that screen. It says little about battery life or animation smoothness on a phone.

## Repeat the review

Use the [motion tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/WalkMotionTest.kt) for matching, clipping, interruption, restoration, zero duration and an immediate reverse tap. [Page tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/PageMotionTest.kt) cover the step, tap routing and tab marker. The [geometry tests](../app/src/test/java/com/elgansayer/shimasanpo/ui/BoatPoseTest.kt) sweep the crop and journey. [Slider tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/SliderInteractionTest.kt) cover draft, keyboard and commitment behaviour.

For a new screen or another product, start with two stills and identify the one object worth carrying. Try a round trip at normal speed before recording it. Compare identical content and display settings. Check a fresh start, a restored screen, a clipped source, a different destination, enlarged type and motion disabled. Try the next action during the first move. Inspect the midpoint at slow speed, then repeat with real input at normal speed. Keep a static alternative to any replay.

The highest-value next test is with learners. Ask someone to pause, jump ahead, go back and say which line will play next. Compare a plain change of view with the connected picture. Record mistaken taps, whether the bookmark is understood and whether the person looks away from the sentence. Shorten or remove a flourish if it gets in the way. Test a physical low-end phone and TalkBack separately from emulator captures.
