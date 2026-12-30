# Follow the boat

**Shima Sanpo for Android · 29–30 December 2026**

Open Player. The sentence and playback controls should be ready on the first frame. The picture has 180 ms to settle.

This walkthrough uses a device with the Japanese course installed. A fresh install starts in the course library. The recording test supplies the Japanese course locally.

<img src="images/motion-frame.webp" width="680" alt="At the same instant the earlier design on the left shows two boats, overlapping headings and competing buttons. On the right a single boat sits in the Player header above the unobscured Japanese.">

[Play the comparison at normal speed](images/motion-crossing.webp) · [Watch the day and night scenes](images/motion-bay.webp) · [See the controls at half speed](images/motion-details.webp) · [Open the design memory](DESIGN-MEMORY.md)

On the left is [the earlier build](https://github.com/elgansayer/shima-sanpo/commit/478e46e322b7c0b08cdd83b12322dfe8408031f2). Its two complete screens dissolve over each other. The name of the conversation crosses the Japanese and a second boat arrives. On the right the painting itself changes size. The name appears beside it once the picture has cleared the gutter.

The side-by-side captures use the same Android 17 emulator at 1080 × 2400, the light theme, default text and line 1 of *Meeting your neighbours*. The recording opens the paused player through the activity’s existing player intent. That keeps the audio phase fixed. The newer build also highlights the current Japanese phrase. The stills are sample 16, counting from zero, with the Compose clock advanced in 16 ms steps. The replay runs at normal speed with a short hold on the first and last frame. It shows what the frames contain. It cannot measure frame rate on a physical phone.

The other two replays isolate native components on a test screen. The bay shows the greeting, forward travel and a reversal by day and night. The controls show Play and Pause, a saved sentence and word, a finger dragging the line slider, a hint, a correct answer and the star. The app presents those controls in their own contexts. All three replays play once when opened.

## What to take from the motion references

The original [22-app review](DESIGN-REVIEW.md#what-the-comparison-covered) helped decide what should be visible. This pass started with [Dribbble’s app animation gallery](https://dribbble.com/tags/app-animation) and followed specific examples of navigation, touch feedback and character acting. I sampled moving shots at multiple points, looking for what stayed put, what moved and how the sequence ended. These are design examples. They provide no evidence that a learner will understand an action or retain more vocabulary.

| Study | What I saw | Decision for Shima Sanpo |
|---|---|---|
| [Joe Schettini · List to detail](https://dribbble.com/shots/11035402-Card-transition-animation-List-View-Detail-View) | A turquoise list item grows into the detail page. Its colour carries through the move. | Match the actual island by identity. A partially scrolled or unrelated image gets no flight. |
| [James Littler · Music Player](https://dribbble.com/shots/4600830-Music-Player) | Album art changes size and angle while it takes on a different role. | Let the panoramic bay become the compact player picture. Keep the horizon level. |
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

These decisions live in [WalkMotion.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/WalkMotion.kt), [IslandScene.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/IslandScene.kt), [BoatPose.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/BoatPose.kt) and [MotionIcons.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/MotionIcons.kt). The [shared control layer](../app/src/main/java/com/elgansayer/shimasanpo/ui/Components.kt) owns the targets, names, tooltips and slider commitments.

## Timing sheet

| Moment | Nominal duration | Constraint |
|---|---:|---|
| Slider grip | 140 ms | Keep a 26 dp measured thumb. Expand only the drawing. |
| Play or Pause | 180 ms | Update the accessible name and action with the player state. Retarget from the current shape. |
| Save a word or sentence | 320 ms | Fill at once. Lift the new mark once. Key by item so an already saved item stays still. |
| Change page, tab or go back | 0 ms | Show the destination at full contrast immediately. Remove the navigation library’s default fade too. |
| Connect two pictures | 180 ms | Move the matched picture independently. Draw the entire caption when the measured gutter clears. |
| Answer a question | 420 ms | Use a check or a lit bulb with a written answer. Avoid shaking an incorrect choice. |
| Change line | 600 ms | Tie the destination to the line and the wake to velocity. A reversal changes the side of the wake. |
| Complete a goal, walk or round | 780 ms | One arc and three glints. Keep the result visible and actionable. |
| Greet the learner | 850 ms | One controller for the boat, lantern and reflection. No idle timer. |

The [machine-readable tokens](../../DESIGN.md) include the easing curves. All durations are at normal Android animation speed. Compose follows [MotionDurationScale](https://developer.android.com/reference/kotlin/androidx/compose/ui/MotionDurationScale). With animation removed, a static pose, the written result and the current action still make sense. See [Android’s navigation guidance](https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation), [shared-element configuration](https://developer.android.com/develop/ui/compose/animation/shared-elements/customize) and the [W3C guidance on motion after an interaction](https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions.html).

## What changed during review

- **A clean start and finish hid an unreadable middle.** The first slow recording showed the duplicate greeting and stacked headings. Moving one picture fixed the duplicate. Clipping the overlay kept the corners round.
- **A fixed delay lost a race.** The title still appeared behind the picture on slower frames. The current version checks the measured picture width against its slot and allows at most 4 dp of the 12 dp gutter to be occupied. As soon as it fits, draw the whole caption at full contrast.
- **The first fix still felt slow.** [The intermediate design](https://github.com/elgansayer/shima-sanpo/commit/208a98319905fa57ad7ee1a6fb270582e4b0a842) separated the headings with a 120 ms fade out and a 170 ms fade in. It looked tidy in a frame comparison. The owner disliked the wait. We removed both fades, including the separate caption fade, switched off default navigation fades across the app and shortened the picture move from 380 to 180 ms. Test at full speed first. Slow motion is a diagnostic tool.
- **A quick second tap showed why the welcome screen should leave immediately.** Keeping Welcome around while Player opened gave the picture three possible locations. A controlled clock caught the stall. Switching directly from Welcome to Your islands removes the third participant.
- **Zero duration alone left two pages visible.** The navigation host kept the old destination around for a couple of frames even after the fades were gone. Its title and some sentence text showed through the gaps in the incoming layout. The page wrapper draws only the destination and removes the old labels from the accessibility tree.
- **The picture crossed the card edge.** The top of the postcard was 63 pixels lower than the Player inset on the test phone. Even a keyframe at time zero left the picture at that old position for two frames. We now measure the destination and place the picture against its top edge immediately. A test with an exaggerated difference in height checks that the pixels below the inset stay clear.
- **One of the tests was measuring the wrong thing.** A parent forced the whole image to fit the test container. The clipping test now asserts the viewport is actually 36 dp high around a 72 dp image. A separate recording scrolled the real Islands list and checked the trip back.
- **Tiny details need both themes.** On night water the first wake looked like two straight bars. Short tapered curves read more like the existing painted ripples.

## What we checked on Android

The instant version passed 11 focused device tests on Android 17. Two compare pixels across the screen change and another checks the space below the picture. The recording uses the activity’s actual navigation graph. For the full runs, see the checks on the pull request for the revision under review.

The build before the speed adjustment passed 407 JVM tests, 61 tests on the Android 8 emulator (API 26) and 65 on the Android 17 emulator (API 37). Eight device cases exercised motion. Lint reported no issues. The temporary recording screen was absent from these runs.

On Android 8 and 17, removing the system animations left Start listening, Pause, Next line and Back usable. A separate check on Android 8 in the optimised preview went from the first line to the third and back one. The home card said *I’m Ken.* and *Line 2 of 15*. After resetting `dumpsys gfxinfo` there, Android counted zero new app frames during a five-second idle sample. That checks for continued drawing on that screen. It says little about battery life or animation smoothness on a phone.

## Repeat the review

Use the [motion tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/WalkMotionTest.kt) for matching, clipping, interruption, restoration, zero duration and an immediate reverse tap. The [geometry tests](../app/src/test/java/com/elgansayer/shimasanpo/ui/BoatPoseTest.kt) sweep the crop and journey. [Slider tests](../app/src/androidTest/java/com/elgansayer/shimasanpo/SliderInteractionTest.kt) cover draft, keyboard and commitment behaviour.

For a new screen or another product, start with two stills and identify the one object worth carrying. Try a round trip at normal speed before recording it. Compare identical content and display settings. Check a fresh start, a restored screen, a clipped source, a different destination, enlarged type and motion disabled. Try the next action during the first move. Inspect the midpoint at slow speed, then repeat with real input at normal speed. Keep a static alternative to any replay.

The highest-value next test is with learners. Ask someone to pause, jump ahead, go back and say which line will play next. Compare a plain change of view with the connected picture. Record mistaken taps, whether the bookmark is understood and whether the person looks away from the sentence. Shorten or remove a flourish if it gets in the way. Test a physical low-end phone and TalkBack separately from emulator captures.
