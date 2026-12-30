# Art direction and motion

Shima Sanpo’s original illustrations were made for the Android redesign on 29 December 2026 with OpenAI ImageGen. The five source prompts are preserved below. The [design memory](DESIGN-MEMORY.md) records the brief, trade-offs and what still needs testing.

## A postcard small enough to read in passing

<img src="../app/src/main/res/drawable-nodpi/island_day.webp" width="620" alt="A bright bay with citrus leaves, a clear stretch of turquoise water and a lighthouse to the right">

<img src="../app/src/main/res/drawable-nodpi/island_night.webp" width="620" alt="The same coastline in moonlight, with the same empty space for a boat">

A Japanese island walk suggested the Seto Inland Sea. A lighthouse makes a fixed destination. Citrus leaves enter from one edge. Wide, calm water leaves the centre free for a small companion. Large shapes, a little paper texture and warm highlights keep the image legible when the whole scene becomes a thumbnail. At night the shoreline stays familiar.

<img src="../app/src/main/res/drawable-nodpi/otter_boat.webp" width="148" alt="A sea otter in headphones in a folded paper boat"> <img src="../app/src/main/res/drawable-nodpi/otter_book.webp" width="148" alt="The same otter reading"> <img src="../app/src/main/res/drawable-nodpi/otter_star.webp" width="148" alt="The otter holding a star">

The headphones connect the character to listening. The boat doubles as a bookmark. A reading pose accompanies a quiet state. The star marks something the person completed. Keep the headline and the Japanese on a predictable solid surface. The character never owns an instruction, a tap target or accessibility focus.

## Build the family in five passes

| Image and production file | Reference to supply | Size used by Android | Inspect at the smallest size |
|---|---|---|---|
| [Day](../app/src/main/res/drawable-nodpi/island_day.webp) | New landscape | 1,440 × 480 opaque | The lighthouse survives a crop. The character has clear water at both ends of the journey. |
| [Boat](../app/src/main/res/drawable-nodpi/otter_boat.webp) | New character | 420 × 384 transparent | Check the folded boat, face and headphones against both backgrounds. |
| [Night](../app/src/main/res/drawable-nodpi/island_night.webp) | Day landscape | 1,440 × 480 opaque | Switch themes without shifting the horizon, coastline or focal point. |
| [Book](../app/src/main/res/drawable-nodpi/otter_book.webp) | Boat character | 420 × 384 transparent | Keep the face, fur and headphones recognisable even without the boat. |
| [Star](../app/src/main/res/drawable-nodpi/otter_star.webp) | Boat character | 420 × 395 transparent | Leave room around the star for movement and the three glints. |

Keep an opaque scene and independent transparent poses. Export the production WebPs under `drawable-nodpi` and check alpha edges on white, black and the illustrated surfaces. Preserve the original PNGs for future edits. The local handoff keeps those masters in `Artwork`. A prompt alone will not reproduce an identical result. Continue from the existing files when matching this family.

## Choreography

[IslandScene.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/IslandScene.kt) paints the scene. [BoatPose.kt](../app/src/main/java/com/elgansayer/shimasanpo/ui/BoatPose.kt) positions the boat and draws the wake. The original paintings stay intact. For examples, timing, controls and the research behind the transitions, see [the motion study](DESIGN-MOTION.md).

| Moment | Behaviour | Reason |
|---|---|---|
| Scene enters | An 850ms arrival with a bob. The lantern glints once, followed by the water beneath it. | Establish the character, then let attention settle on the action. |
| Welcome to Islands | Switch directly to the same bay and settled boat. | Avoid a second greeting and make Start listening available. |
| Islands to Player and back | Tuck the whole postcard into the thumbnail over 288ms. Let the caption follow its edge. Reverse the change on return. | Keep the horizon visible, the boat proportional and the sentence clear. |
| Change main tab | Fold the mint selection into a bead for a 300ms hop. Use the outside gutter on the rail. | Show where the learner went while the icons and their labels stay still. |
| The line changes | 600ms travel to the clamped position. The wake follows the change in direction. | Link distance to actual progress. Keep the sentence still. |
| Waiting to answer | A static book pose and a written prompt | Avoid competing with the learner’s thinking time. |
| A goal, round or walk ends | One 780ms arc, up to 8% lift and 6% growth, 5-degree tilt, three rising glints | Give completion a distinct moment. Keep the written result after it settles. |
| A meter advances | [Practice](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/PracticePanel.kt) uses 300ms. [Daily progress](../app/src/main/java/com/elgansayer/shimasanpo/ui/screens/ReviewProgress.kt) uses 350ms. | Local feedback should finish sooner than character movement. |

In the full scene the boat occupies a quarter of the available width. In the narrow crop it uses 46% with a shorter journey. Preview both endpoints. Keep the character away from the lighthouse. On a short landscape window, use art alongside the action if it fits. Remove or reduce it before displacing the action. In the player show either the thumbnail or the wider view. Check [the tablet at night](images/player-tablet.png).

The native animations follow Android’s animator scale. Check the finished state with **Remove animations** enabled, including the absence of glints. The browser demonstration uses reduced motion. In both versions input stays available. Keep written position and result visible even if an image fails.

## Prompts from the session

These are the original generation inputs. Follow the reference column above when adapting an existing illustration. For a different product, first identify a progress cue that belongs to that activity. Replace the character, setting and palette if they would feel borrowed.

### 1. Morning at the lighthouse

[Production image](../app/src/main/res/drawable-nodpi/island_day.webp)

```text
Use case: illustration-story. Asset type: original panoramic landscape plate for a tiny 3:1 wide illustration at the top of Shima Sanpo, a joyful Japanese listening app for adults. Make a flat, full-bleed, very wide horizontal panorama, aspect ratio 3:1. No user interface. A beautiful little island in the Seto Inland Sea, seen from the water on a warm summer day. Confident, joyful, clean, art-directed Japanese travel poster meets contemporary cut-paper picture book with a hint of printed gouache texture, large simple shapes that read at very small size, crisp curved edges, expressive asymmetric composition, no outlines. On the RIGHT third, the main focus is one red and warm-white striped lighthouse with a coral cap on an emerald hill dotted with two little cream houses with terracotta roofs and chunky round trees and a sandy rocky shore. Across the far LEFT edge an overhanging sprig of vivid green citrus leaves and two orange mandarins just entering the frame, faint hazy blue mountainous Japanese islands receding towards the horizon and a thin sweeping brush of cream cloud. Three little white seabirds. Rich sky-blue sky above. The lower 40 percent is calm luminous aquamarine water with a few groups of broad, light horizontal ripple shapes and tiny sun glints. Keep the center-left (around 32% across) spacious, uncluttered bright sky and open water, because a small animated boat will be added there by the app later. Horizon just below centre. Keep all important objects in the middle 65 percent vertically. Luminous modern coordinated palette of jade, warm yellow, turquoise, sky blue and vermilion. No boat, no people or characters, no written text, no marks, no border, no drop shadow, no vignette, no framing device. Avoid excessive detail. This is the actual scenic artwork only.
```

### 2. The navigator

[Production image](../app/src/main/res/drawable-nodpi/otter_boat.webp)

```text
Use case: illustration-story. Asset type: a single original, beautifully designed transparent mascot illustration for Shima Sanpo, a cheerful Japanese listening app. Draw a lovable little sea otter with big apricot-orange and cream over-ear headphones, sitting INSIDE a single white origami paper boat. Front three-quarter view, pointed bow towards the right. An inviting happy expression, smiling up at us, with a rounded chocolate-brown head, tiny round ears peeking out, shiny dark oval eyes with a tiny white catchlight, warm cream double-lobed muzzle and chest, simple black oval nose, a few thin whiskers, gently rosy cheeks. A little mint green scarf tied at neck and trailing to its left. One paw waving hello at the viewer, one paw resting on the edge of the boat. The ear cups are clearly visible, no wire. The white boat has distinctly bold triangular folds shaded with pale sky blue and a coral orange folded inner triangle. ONE otter, ONE simple folded boat, big clear silhouette. Made to read at 88px, generous round shapes and friendly proportions, meticulously balanced as if hand-crafted for a premium Japanese picture book. Flat color planes with soft printed gouache texture and a few solid shadows. Sparing dark warm hand-inked linework. Joyful, playful and modern. Isolated, neatly centered, all outer edges intact, very small transparent margin all around, original character with no likeness to existing mascots. TRUE TRANSPARENT cutout, no water or ripples, no surrounding shapes or background, no ground shadow, no sticker border, no glitter, no letters, no graphics, no type.
```

### 3. Moonlight on the same bay

[Production image](../app/src/main/res/drawable-nodpi/island_night.webp)

```text
Use case: lighting-weather. Edit this exact illustration to be an enchanting moonlit Japanese island voyage. Keep the extra wide ratio, horizon, layout, grain, brushwork, shapes, scale and framing. Same Seto lighthouse hill, foreground mandarins and leaves in the top left, clear open water in the lower third, distant mountains and soft clouds. Transform daytime into rich navy-to-ink blue twilight sky and tranquil dark blue teal water with a few moonlight ripples in blue. Keep the whole composition low-luminance and legible for an app in dark mode. A few small warm gold pinprick stars, a tiny gold crescent moon high around the middle. In place of the seagulls, a couple of stars. Warm light glows in the windows and lantern-room of the lighthouse with one subtle golden shaft of light stretching to the left and glinting on the water. Absolutely no boats or characters, no text, no frame or border. Maintain the exact same broad 3:1 panoramic composition and the clear center-left open space for a boat to be overlaid later.
```

### 4. A quiet minute

[Production image](../app/src/main/res/drawable-nodpi/otter_book.webp)

```text
Use case: identity-preserve. Make a second distinct pose of this same original sea otter mascot from the reference. This time it is a student holding open a deep jade-teal field notebook with a tiny gold embossed four-pointed star on the cover and a coral bookmark. It is studiously peeking over the book, one little paw on each side of the open notebook, looking down at the pages with a softly smiling closed mouth and happily curious dark oval eyes, its head tilted slightly in the opposite direction. Keep the same big round apricot headphones, distinctive cream mounded muzzle, whiskers, rosy cheeks, mint-green scarf trailing a little to the side, warm brown fur, proportions and gorgeous confident simple printed gouache and hand ink style. The book replaces the paper boat entirely, in the same space below its chin. No boat or water. Bust portrait ending at the book, no legs. Center the composition with all edges intact and a small transparent margin around the whole silhouette. Works at small icon size. True transparent cutout, no shadows, no surrounding shapes, no ground, no background, no sticker border, no text, no letters or numbers.
```

### 5. A star earned

[Production image](../app/src/main/res/drawable-nodpi/otter_star.webp)

```text
Use case: identity-preserve. Create a playful celebration pose of this same original otter, a joyful little victory moment when a learner completes a listening walk. Keep the exact warm brown fur, mint green scarf, oversized apricot-orange headphones, little paws, cute cream double muzzle, cheeks, nose and same bold simple hand-painted illustration style with soft gouache grain. Change its pose: beaming, eyes curved shut from joy, both paws up, triumphantly hugging a glossy large five-pointed yellow-orange smiling star at its chest. Front view with a slightly cocked head, a few floating golden four-point star sparkles around it. The golden star replaces the boat at the bottom. No boat or scenery. Just the otter and star as one charming isolated vignette. Bust portrait ending at the star with no legs, no text, letters, watermark, frame or ground shadow. Must work at small icon size. Entire silhouette centered and fully visible within bounds, including the headphones and star, with a little transparent margin all around. True transparent cutout.
```
