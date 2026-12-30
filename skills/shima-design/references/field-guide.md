# Making a powerful app easy to start

A reusable field guide from Shima Sanpo. Use the parts that match the problem. In a language app the important object may be a sentence. In a transit app it might be the next departure. A screen can look sparse and still make a person remember too much.

## Find the moment that earns the app another visit

Ask what a person can accomplish within a few seconds, what they must be able to do later, and what they cannot afford to lose. Watch the first meaningful action and the first interruption. Describe them with verbs a person would use.

For a walk, “hear the next line” is a better design brief than “redesign the dashboard”. It immediately raises useful questions. Which line? Can I listen with my phone locked? Where will I be if I pause to check a word?

Capture the current experience before drawing a replacement. Use the same starting data on both versions. Include the first screen without scrolling and the destination after the tap. For an existing app, inspect the callback, saved state and result as well as the label.

| Moment | Look for | A revealing check |
|---|---|---|
| First use | An action that promises history, configuration in the way, a button that moves | Load slowly. Try the sample and return. Can a beginner tell what starts the real task? |
| Returning | An ambiguous “Continue”, repeated entry points or an unexpected reset | Start in the middle, pause and return through a different tab. Ask what will open. |
| Detour | A search hit or example that changes something elsewhere | Save the exact item and scope, follow a result, go back, then resume. |
| Failure | An empty or accusatory error, a disabled main action with no alternative | Withdraw a dependency. Can the person still accomplish something and recover in place? |
| Completion | A success screen that vanishes, a queue that shrinks or unsaved work | Finish the last item, rotate or resize, then repeat the final action. |
| Expert use | An everyday tool moved behind several menus | Repeat the frequent adjustment. Count the taps, precision and context lost. |

Run the installation you intend to ship once with **no sample data**. A demonstration account may skip the hardest choice. Load the longest real catalogue entry next. Decide how to show one relevant result, the cost of choosing it and where to inspect the alternatives. Check that a failed request and an empty result lead somewhere useful.

## Decide what deserves the first screen

Draw the smallest complete path on paper. Name the current object, the primary action and any consequence that somebody must understand before committing. Put the next decision near its object. Keep urgent status, safety information and essential alternatives visible even if used rarely.

Separate what somebody changes every few seconds from what they set once per session and what they set once per device. In Shima Sanpo that meant playback on screen, the timer in a sheet and the speech engine behind setup details. A time limit central to another product might belong on its first screen.

When a feature moves, write down its new route. A change that saves space on every sentence can be worth an extra tap once per walk. An extra tap on every sentence is a very different cost. An expert shortcut can coexist with an obvious beginner route.

### Know when to forget

Preserving a bookmark makes sense for one learner. On a shared library kiosk a search detour should preserve the current visitor’s three scanned books, while finishing, cancelling or timing out should end their private view. Check Back, any receipt and a late response arriving after the next person starts. Establish when a loan becomes real before naming the button or offering Undo. A cleared screen says nothing about whether a transaction committed. Test the handoff with two simulated visitors.

## Choose a control by simulating a mistake

| If the person wants to… | Start with | Then try to break it |
|---|---|---|
| Turn something on or off | A switch with a positive label | Does turning it off remove work or only hide it? Explain the effect. |
| Compare names or a few exact alternatives | Visible choices if they fit, otherwise a labelled picker | Is a crucial choice hidden? Can names wrap? Does selection have a non-colour cue? |
| Explore an ordered amount or position | Slider, value with units, precise buttons and accessible actions | Reach both ends with taps. Use a keyboard. Try the smallest useful change. Restore an older value. |
| Enter an exact, broad or high-stakes value | Validated input, step controls or an appropriate native picker | Try a value between presets, a typo, cancel and undo. Keep consequences explicit. |
| Find an item among many | Search with context, or a preview of a meaningful position | Go to a match and back. Change the list while the picker is open. |
| Hear one tricky phrase at a different pace | A local, temporary replay experiment | Does the next phrase return to the saved pace? Compare with opening the full speed setting. |

For each adjustable control, specify **what changes during the gesture**, **when it takes effect** and **how to back out**. Text size can preview live. A scrub may show the candidate position and seek once on release. A page jump may preview an item but wait for confirmation. Avoid a hidden double commitment. Do not require a drag to complete an essential task. [W3C explains single-pointer alternatives](https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html).

For uneven stops, let the thumb index a supported list and show the real value. Preserve valid older settings. When available stops change, replace stale draft state before formatting a label. Automatic updates should avoid user-only haptics or announcements.

## Give the product its own personality

Look for something already present in the task that can carry progress, recognition or relief. In Shima Sanpo the audio position gave the illustrator a reason to move a boat. A recipe can mark the current cooking step. A photo tool can make the selected edit visible in the image itself.

Sketch the smallest state first. An illustration that competes with the work at that size can move to a larger view, a starting point or a genuine finish. Keep text on predictable backgrounds. Check the frame with no motion, no colour distinction and no illustration. Keep the result understandable in words. A calm product can use no character at all.

## Check what happens between the screens

Choose one object the person should recognise on both sides of the interaction. In a photo editor this might be the selected shot. Give it a stable identity. When the editor opens a different shot, the original thumbnail is off screen, or the image would cover a reading task, use a simple change of view.

Try the change at normal speed. Separate the time until a person can read and act from the time until the last movement settles. Shima Sanpo’s owner disliked the slow page fade and explicitly welcomed hero transitions. A 288 ms postcard move keeps the learner’s place in view. A small step distinguishes a settings detail from its parent. A direct switch works when both views already share the same picture. Check the navigation library’s defaults on Back and on less common routes too.

Record the same round trip before and after, then stop it halfway. Count copies of the object, read the labels and try the next action before anything settles. Reverse the action, restore the screen, change the text size and turn motion off. A restored selection should look selected without celebrating a second time. Let the available space determine when neighbouring text can appear.

Use a controlled clock to inspect intermediate frames. Use ordinary input to assess responsiveness. Report the device, speed and interruptions separately. An attractive recording cannot establish that someone understood the change.

## Compare ideas with the same evidence

Choose competitors for a specific question. Include close peers and at least one adjacent product if it teaches something the peers miss. Record dates, platform, locale and source type when known. Keep a screenshot observation separate from the designer’s stated intent and your own inference. Check an actual task in the app before making a claim about effort. Keep source links and original notes. Avoid copying production artwork.

Compare options on the same device, content, accessibility settings and starting state. Separate discoverability, cost of a repeated action, error recovery and clarity of the result. Explain the loss as well as the gain. Use the [record forms](templates.md) to preserve a result someone can challenge later.

## Worked transfer to a recipe app

A cook starts midway through a recipe with wet hands. The existing page lists every ingredient, four timer presets and every instruction. The cook wants to finish the current step without losing the timer while checking a substitution.

- Keep “Step 4 of 8 · Fold in the whites” and an explicit next-step action in view. Put an active timer and a way to stop it where the cook can always reach them. Keep any necessary warnings visible.
- Attach substitutions to the ingredient. Closing the detail returns to the same step and running timer. Rotation preserves both. Tapping a recipe search result previews a different recipe without replacing the active one.
- Use plus and minus or a numeric input for servings if exact portions matter. A continuous scrub across eight short steps could skip an instruction. Test it against labelled Previous and Next before choosing.
- On finishing, show a short check mark and a persistent written result. A person who disables motion gets the same information.
- Give a cook the substitution task without pointing to a control. If they leave the recipe or lose the timer, review the detour before polishing the colours.

## Worked transfer to a photo editor

An editor needs to adjust exposure, compare it with the original and undo one change. Keep the image still, put the selected adjustment and its measured value together, preview continuously, and create a single undo entry at the end of the drag. Support exact entry or step buttons. Presets with names need visible samples. A before-and-after control should work without a sustained press. Ask someone to make a small edit and return to the original without losing their crop.

Here the picture itself carries feedback. Adding a character over the preview or confirming every adjustment would work against the task. A slider is useful for exposure, a poor sole control for choosing a file, and unnecessary for Undo.
