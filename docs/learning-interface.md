# Shima Sanpo on Android, iOS and web

The first decision is a learning language. Then the app opens into Islands and leads with a lesson someone can start or resume. A learner should see the same place after closing the reader, taking a detour into Study or returning to the app. The course can be short or extensive. Its length and available activities come from the selected language's content.

The [design contract](../DESIGN.md) defines the shared components, motion and accessibility requirements. The [Android design memory](../android/docs/DESIGN-MEMORY.md) records earlier decisions and test evidence. The [100-app survey](language-apps.md) documents the comparisons behind the current direction.

## A place to continue

| Screen | What comes first | What belongs nearby |
| --- | --- | --- |
| Welcome | Choose a learning language and confirm it explicitly. | Search names, endonyms and language codes. Offer app language separately before individual preferences are known. |
| Islands | Show an actual lesson with its title, place and one Start or Continue action. | Use an illustrated postcard for that lesson. Put available lessons on a quiet illustrated trail. Show a review cue when something is due. |
| Reader | Give the sentence the most space. | Tuck audio, previous and next close to the line. Keep screen-specific text options reachable. Put export and library actions under More. |
| Study | Offer the activities supported by the selected language and lesson. | Name the content that opens and distinguish a reading aid from a translation. |
| Review | Show what is due and give the round a clear start. | Hold each result long enough to understand it. Offer a defined next action when the round ends. |
| Progress | Show the learner’s actual place and activity. | Name the time range. Keep counts, bookmarks and history scoped to the learning language. |
| Create | Give the original and meaning their own fields. | Keep a manual save path available. Use the selected learning language and independent meaning preference. |
| Settings | Keep learning, meanings and app language together. | Group reading and appearance, playback and voices, practice, downloads, and data separately. Show the current value with each choice. |

Use the same six destinations in each language. A compact screen gets labelled bottom tabs. A desktop has a labelled rail. Keep navigation, action labels and feedback recognisable across surfaces. A lesson can use a focused layout while the learner reads or listens.

Open **Settings** from the bottom tabs on a phone or the rail in a desktop or wide layout. In **Language**, tap **Change learning language** to show the chooser again. The meanings and app language controls sit beside it. Return with **Islands**. These controls work without gestures.

| Section | Native Android | Website and iOS app |
| --- | --- | --- |
| Welcome, Islands, Create and Settings | Compose screens with native controls and stored preferences. | Shared browser screens. The iOS app packages the same website assets through Capacitor. |
| Reader, Study, Review and Progress | Native lesson and player routes. Available activities depend on the installed material. | Shared lesson and review routes. Pinyin, Zhuyin and other reading forms appear when the selected lesson supplies them. |
| Extended Japanese course | Bundled course with the dedicated Japanese walk, writing system, kanji and exam activities. | The same bundled curriculum. The website caches it after opening it. iOS ships it in the app assets. |
| Other languages | Download available introductory courses or create and import islands. | Same published catalog and introductory scope. Downloaded material and progress are kept on that installation. |

Use Library backup and import to move personal islands between installations. Native speech, background playback and export each depend on platform capabilities. See [the iOS project guide](../ios/README.md) for running the Capacitor app and device requirements.

## Colour and type

The native token set remains in the [Android design contract](../DESIGN.md). The web uses corresponding colours with a pale sand canvas. At night the same elements use deep teal surfaces and mint actions. The system preference is the starting point. A learner’s explicit appearance choice takes priority.

| Role | Web day colour | Use |
| --- | --- | --- |
| Canvas | `#F8F4E8` | Warm paper around the workspace. |
| Reading surface | `#FFFDF7` | Solid background behind the lesson and key settings. |
| Ink | `#142F39` | Titles, lesson text and labels. |
| Primary | `#00665C` | The next consequential action. |
| Selected | `#CCEEE1` | Selected language, active tab and focused choices. |
| Sand | `#FFF0C8` | A small lesson-trail marker, due cue or the language settings card. |
| Coral | `#A95341` | A limited warm accent on a meaningful landmark. |

The web self-hosts Nunito for display headings, with the [SIL Open Font License](../web/assets/nunito-OFL.txt) alongside its files. Keep controls, descriptions and lesson scripts in the system font stack. Native script support, text scaling, language attributes and writing direction take precedence over a display face.

Use a 48-pixel web target or 48-dp native target for the main actions. At short heights or large text sizes, shrink or move the artwork first. Keep readable line lengths and let labels wrap where translations run long. Color may reinforce a status. Pair it with a written state, icon or selection marker.

## Reusable components

- **Lesson postcard.** The bay and boat belong to the lesson a person can open. Keep text in a solid area next to the art or below it. Place one prominent action in the card.
- **Lesson trail.** Start under the current postcard. Connect actual lesson rows with small landmarks. Let titles, previews and status carry the hierarchy.
- **Language settings.** Give the learning language and meanings language their own labelled choices. A change opens the appropriate workspace and keeps other languages’ saved progress.
- **Tabs and actions.** Use concise labels and a consistent icon stroke. A filled button marks the primary action and gets a short pressed response. Keep keyboard focus visible.
- **Illustrations.** Use the day and night bay and the otter poses already documented in the [art direction](../android/docs/DESIGN-ART.md). The reading pose fits the chooser. The boat fits a current lesson. Use the star after a real achievement.

Check one fresh installation, one returning learner and one change of learning language. Try a mixed-script lesson, unavailable audio, offline content, right-to-left controls and enlarged system text. These are separate cases. A rendered frame does not establish that the learner’s place or language preferences survive the next visit.
