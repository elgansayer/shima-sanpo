# Study a shared Japanese passage

When reading in another app, choose **Study in Shima Sanpo** from Android Share. Read the passage, see which words the offline dictionary found in each sentence, and choose what to save for later. **Save selected** puts words in Words and sentences in the Shared sentences island. **Done** returns to the source app after saving. Cancel or Back discards everything you did not save and returns you to the source app. The selected-text lookup from #86 remains a quick way to check a word while reading.

The pilot’s share label, controls and save messages use English across device locales.

## Optional image card

Prototype one PNG per selected vocabulary entry. Put the spelling first, the reading underneath, then the chosen gloss. Use the existing type and colours, with a readable Japanese font and room for long glosses. Include any required dictionary credit or licence notice in the image itself, where it travels with the card. Confirm the applicable terms for the actual gloss source before enabling export. Leave the source sentence, surrounding passage, source app and URL off the card. If a field cannot be filled from the entry, explain why the card is unavailable.

Show the rendered PNG in the preview and pass that same file to Android Share only after the learner taps **Share image**. Any change to the entry or gloss returns to preview before sending. A receiving app can resize or re-encode the image after handoff. Keep the image in app cache, grant the receiving app temporary access, and expire the cached file without interrupting the recipient. Cancel before sharing without creating a saved item or putting an image in the gallery. PNG export is a follow-up proposal.

## Network options

Evaluate each option independently. Before enabling one, document the provider, the exact fields it would receive, its retention and training terms, the content rights required, and the per-use cost and limits. Show the destination and exact outgoing text or URL, then require an explicit send for that request. Opening a share or a text selection triggers no network action. A refusal, timeout, loss of connectivity or exhausted quota leaves the offline preview and save flow available.

| Option | Privacy | Content rights | Cost | Offline fallback |
| --- | --- | --- | --- | --- |
| Article link import | Full URLs can expose account, tracking and access tokens. Show the exact URL before fetching and avoid sending credentials or cookies. | Check the publisher's terms and permitted use. Respect paywalls and access controls. Avoid keeping full article copies. | Budget for fetches, extraction failures and repeated requests. | Copy the permitted excerpt in the source app and share it as text. |
| Translation | The selected text and target language go to the translation provider. Let the learner shorten the excerpt before sending. | Confirm permission to transmit the excerpt. Treat public sharing of the translation as a separate rights decision. | Estimate by character or token count. Show a limit before submission. | Use local vocabulary glosses and keep selected lines available for later study. |
| Grammar feedback | Personal writing can include names and private details. Send only the sentence the learner asks about. | Check permission for third-party examples and whether the provider can retain or reuse them. | Budget for input, feedback and any learner-requested follow-up. | Show the local reading and vocabulary analysis and keep the original sentence. |
| Summary | Summarising may require a longer passage and expose more context. Show the entire outgoing excerpt and cap its length. | Check whether the excerpt can be transmitted and whether the resulting summary can be stored or shared. | Estimate long input plus generated output and cap both. | Let the learner select the key sentences manually. |

## Android device checks

Record the build, Android version and source app used. Run the share cases from a note app and a browser that can share a selected excerpt. These checks require a device or emulator.

- In airplane mode, share a multi-sentence Japanese passage. Confirm the preview shows the shared text, vocabulary appears with its sentence, and only the chosen words and sentences are saved. Reopen Words and the Shared sentences island to confirm they survived.
- Repeat the share. Select the same item again along with a new one and confirm the saved list has one copy of the existing item and one new item.
- Make a selection without saving, then try both **Cancel** and system Back in separate runs. Verify that each returns to the same position in the source app and no item is added. Reopen the share and confirm the previous choices are gone. Check that **Done** after saving also returns to the source app, including after a cold start of Shima Sanpo.
- Share blank text, a URL alone, text without Japanese, and an image or file. Check that unsupported content either leaves the study action out of the chooser or shows a dismissible explanation. Try a passage over 2,000 characters and check the shorter-excerpt message. Confirm nothing was saved or fetched.
- Rotate or recreate the preview with unsaved choices, then close it. Confirm the unsaved passage cannot be recovered from the app's study data. Repeat with large text and TalkBack to make sure each choice and the save and cancel controls stay usable.
- Use **Look up in Shima Sanpo** from the source app's text-selection menu. Check that the #86 route remains read-only, works offline and returns to the source app.
- If image export is built later, verify a receiving app gets the same PNG shown in preview before any resizing by that app. Check long readings, glosses, required credit and chooser cancellation.
