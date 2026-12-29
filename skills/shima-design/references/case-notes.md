# The Shima Sanpo case

A compact record for use outside the original repository. The [screen-by-screen review and research](https://github.com/elgansayer/shima-sanpo/blob/6186f9eb8fa9cb0e7cec0199f69aecbe4e1159f0/android/docs/DESIGN-REVIEW.md) describes the Android design as of 29 December 2026. The method can travel to another app. The visual identity is specific to this one.

## The request and the constraint

Keep the depth of a Japanese learning app while making a walk feel easy to start. The brief favoured more sliders, brighter colour, warmth and cute animation. The product also serves low-vision readers. The design had to work while walking, on a small screen and when a voice was unavailable. An award was an aspiration. A working first listen and a reliable return gave us something observable.

The default practice sequence plays Japanese, gives the English meaning, leaves a gap to answer, then plays Japanese again. This makes a good unit for review. The whole app can be tested by following a single sentence from its spoken form through search, a course section, a recall card and a missed answer.

## What informed the choices

We examined 131 promotional screenshots across 22 Android listings. The two top tens were worldwide [downloads, 1 January to 3 December 2025](https://www.statista.com/statistics/1239522/top-language-learning-apps-downloads/) and [revenue, 1 January to 17 June 2026](https://www.statista.com/statistics/1239610/top-language-learning-apps-by-revenue/). Eight apps appeared in both lists. Ten further products covered Japanese, audio, vocabulary and review. Store presentations vary over time and by locale. A ranking selected examples. It cannot establish why people used an app.

### Make the start recognisable

[Duolingo](https://play.google.com/store/apps/details?id=com.duolingo&hl=en&gl=US) · [Busuu](https://play.google.com/store/apps/details?id=com.busuu.android.enc&hl=en&gl=US) · [Babbel](https://play.google.com/store/apps/details?id=com.babbel.mobile.android.en&hl=en&gl=US) · [Seekho](https://play.google.com/store/apps/details?id=com.seekho.android&hl=en&gl=IN)

Paths, checkpoints, situations and recommendations point to a starting point. We chose the current conversation, with a route to all islands. A fixed path can get in the way of free exploration. Ask someone to start a walk and someone else to find a different lesson.

### Protect the active phrase

[Pimsleur](https://play.google.com/store/apps/details?id=com.simonandschuster.pimsleur.unified.android&hl=en&gl=US) · [Speak](https://play.google.com/store/apps/details?id=com.selabs.speak&hl=en&gl=US) · [Praktika](https://play.google.com/store/apps/details?id=ai.praktika.android&hl=en&gl=US) · [Loora](https://play.google.com/store/apps/details?id=com.loora.app&hl=en&gl=US) · [Memrise](https://play.google.com/store/apps/details?id=com.memrise.android.memrisecompanion&hl=en&gl=US)

Audio controls, short prompts, one large interaction target and everyday expressions drew attention to the current task. The timer moved out of the sentence area. A large character or transcript could squeeze out the controls. Test a long line at maximum text size in a short window.

### Keep feedback attached to the attempt

[ELSA](https://play.google.com/store/apps/details?id=us.nobarriers.elsa&hl=en&gl=US) · [Learna](https://play.google.com/store/apps/details?id=com.codeway.aitutor&hl=en&gl=US) · [HelloTalk](https://play.google.com/store/apps/details?id=com.hellotalk&hl=en&gl=US) · [English Seekho](https://play.google.com/store/apps/details?id=com.bolo.android&hl=en&gl=IN) · [Epop](https://play.google.com/store/apps/details?id=kr.epopsoft.word&hl=en&gl=US) · [AnkiDroid](https://play.google.com/store/apps/details?id=com.ichi2.anki&hl=en&gl=US)

Corrections, listening cues, example notes and review decisions appeared near their subject. We kept the full line and the selected answer until the learner moves on. Feedback can become a second lesson. Check whether the next action remains clear after a miss, a rotation and a retry.

### Use a picture where it earns attention

[Drops](https://play.google.com/store/apps/details?id=com.languagedrops.drops.international&hl=en&gl=US) · [Rosetta Stone](https://play.google.com/store/apps/details?id=air.com.rosettastone.mobile.CoursePlayer&hl=en&gl=US)

Pictures provided context for a short task. We put a bright scene at the start and a small marker by the player. Visual novelty may compete with the language. Compare the screen with motion off, enlarged text and no picture.

### Make details reachable from the example

[LingoDeer](https://play.google.com/store/apps/details?id=com.lingodeer&hl=en&gl=US) · [Satori Reader](https://play.google.com/store/apps/details?id=com.braksoftware.SatoriReader&hl=en&gl=US) · [Bunpro](https://play.google.com/store/apps/details?id=bunpro.jp.bunpro_srs&hl=en&gl=US) · [renshuu](https://play.google.com/store/apps/details?id=com.renshuu.renshuu_org&hl=en&gl=US) · [HeyJapan](https://play.google.com/store/apps/details?id=com.eup.heyjapan&hl=en&gl=US)

Character study, local lookup, short examples and progress near the work suggested following a phrase into its details and back. A dictionary link can spoil a question or move playback. Verify that the prompt stays fair and the original bookmark remains intact.

[Duolingo’s account of its home screen](https://blog.duolingo.com/new-duolingo-home-screen-design/) explains the difficulty of deciding what to practise next. [Apple’s CapWords story](https://developer.apple.com/articles/capwords/) offered an additional example of motion attached to a real learning action. These sources informed our interpretation. We did not conduct comparative learner trials.

## What the implementation taught us

- **One destination can have too many entrances.** A current lesson appeared on the home card, in the list and in the player strip. Keep one card. Show a mini player once it scrolls away during a walk.
- **A truthful label depends on the right state.** The greeting was pausing an idle lesson, making the first real visit look like a return. Separately, the course card implied prior study. Use the actual lesson status and show the section that opens.
- **The place being read and the place being heard can differ.** A word lookup opens the exact line. It has no permission to seek the player. A course jump selects an exercise at the requested section. Manual line changes reveal the start of the new line.
- **A result must outlive the calculation that produced it.** Correct answers leave the due list. A round built from that live list could remove its own feedback. Keep the round IDs and visible answer through recreation. Let the person decide when to advance.
- **The same component can have different consequences.** Text size previews continuously. A line slider commits on release. A timer or page picker confirms separately. Every slider has precise steps. Choices such as voice and script stay labelled.
- **A little joy has a job.** The otter in a paper boat marks position, reads during quiet moments and holds a star on completion. Keep written progress, a static final frame and a steady text area. Avoid a permanent animation loop.

## Evidence and the next question

At 1,080 × 2,400 on one Android 17 emulator, the sample button centre moved from 94% to 41% of screen height. Start learning moved from below the first screen to 50%. Exact copies of the current title on Islands fell from three to one. Clickable targets on that screen fell only from 18 to 17 because another lesson fit. The gain was clearer hierarchy. No learner speed or preference was measured.

The Android 8 and 17 suites passed 53 and 57 cases respectively at the end of the session. An earlier preview timed out on wake. Later screen-off playback and six touch cycles on Android 17 passed. The cause of the first failure remained open.

A useful next study is to ask a newcomer to listen for five minutes without naming the clock. Compare a text label against the icon under the same conditions. Keep the main action reachable at large type. Test real walking conditions and assistive technology separately. A **Hear slowly** experiment was available only in the browser demonstration. An extra permanent player button was never established as necessary.
