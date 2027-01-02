# Shared study UX on Shima Web

The initial browser baseline was `99269a72520eab2ffcc177148393994c31e30228`.
The nine stages keep Shima's Japanese player and multilingual library
available through their existing routes. KanaPanel remains the reading
application and its study packs transfer through an explicit file.

| Stage | Path and evidence | Limits |
| --- | --- | --- |
| Visual coverage | `web/tests/ui-browser.test.mjs` captures Islands, Study, Review, Progress and Settings at tablet and short landscape sizes. The desktop capture walks repeat, recall, practice, patterns, exams and kanji. Captures also cover the personal island builder, 320px contrast, Thai and Japanese imported lines, and the showcase. `web/tests/browser.test.mjs` captures Create. Pixel review of Settings and Thai exposed orphaned letters missed by page-width checks. Their regression tests now measure text within the individual actions. | The supplied captures are representative of these routes. They do not cover every lesson, dialog, exam or state. |
| Accessible input | Real Chrome checks native controls, language and direction, keyboard activation, Escape and focus return after inspection, the skip link, form semantics, wrapped navigation, themes and reduced motion. Nonfocused skip links remain out of the rendered page. | Chrome's accessibility tree and keyboard tests do not substitute for TalkBack, VoiceOver or physical touch testing. |
| Settings and controls | Japanese course, player and multilingual library use the same display controls. Layout reflows at larger sizes, and distinct scripts have independent switches. Existing shared reading and romanization preferences supply the defaults until a specific script is changed. Translation visibility and scale, playback settings and menu language remain separate. | The browser stores these display preferences locally. Native picker and system units remain specific to their platform. |
| Island transfer | The real Chrome file picker opens KanaPanel production files from [interop](../../spec/island-pack/examples/interop/README.md). Japanese v1 imports, date-only replay leaves existing progress and content intact, changed material remains separate, Thai v1 and invalid inputs are rejected, and a simulated storage abort leaves the library unchanged. The exact production Thai v2 file renders the original, Thai word spacing, Thai-Latn romanization and English meaning. Learners can reveal, grade and restore a review on the imported line. Legacy Japanese import, restart and re-export keep Unicode title, context and origin. Anki output matches the KanaPanel-generated file. | KanaPanel continues to offer explicit v1 export. Each app stores its library independently. |
| Saved study | Create and reader lookup can save a word, reading and source sentence. A reader star carries local source IDs and can reopen the original line. Hidden meanings stay out of new saves. Existing stored stars with a meaning respect the current reveal preference. Browser tests exercise save, source return and deletion. Concurrent example saves update one locally authored island without changing a same-named import, including a Shima export. | Older stars without source IDs can still show and speak their saved sentence. |
| First use and return | Browser scripts choose a learning language, open a real lesson, return to the library and restore the previous screen or line after reload. The built-in player keeps the accessibility paths for an unavailable voice. | The test speech engine verifies readiness and restoration. It does not measure first audible sound on a device. |
| Feedback and motion | Imported, already-present and rejected packs report distinct states. A star announces success after committing. A dictionary failure leaves the open inspection readable. The theme switch and the system reduced-motion test both preserve usable controls. | New UI copy is localized in the supported browser menus. These translations have no independent native-language review in this task. |
| Speed and recovery | Dictionary analysis reuses an in-flight pack read and avoids publishing a stale dictionary after install or removal. With the same Node 24.15.0 harness, three fresh in-memory runs fetched the Japanese pack 3 times each before the fix and once each after it. Before timings were 600.0–713.3 ms, median 708.0 ms. After timings were 221.0–227.2 ms, median 224.2 ms. Chrome also opened inspection while the dictionary lookup was held, then restored focus when it was cancelled. | These are local filesystem-backed dictionary reads and decompressions in a new VM per run. They are not field or network latency measurements. |
| Integration | Run `./.factory/verify.sh` at the published revision. It checks the web build, tests, generated tokens, checksums and server suite. Review tracked distribution output only and preserve independent Android and iOS jobs. | Device, CI and human evaluation are separate evidence recorded on the pull request. |

To repeat the local captures from the repository root, run
`RI_UI_CAPTURE="$HOME/.cache/shima-nine-stages/visual-final" node --test web/tests/ui-browser.test.mjs web/tests/browser.test.mjs`.
The local profile and generated files are disposable. Gallery and browser
tests use synthetic input and the test fixture directory. Captures stay on
the workstation.

To replay the performance check, use
`node --test --test-name-pattern="simultaneous cold lookups" web/tests/sentenceanalysis.test.mjs`.
The before runs used the analysis source at `37042046ed48dafcc0bd3d31b17eae21af743239`
with the same test and dictionary assets. Warm repeats make no new pack reads.

The OFL notice files alongside the optional browser fonts are exact copies
of Android's notices, including the original line 21 trailing space. The
remaining paths pass the normal diff whitespace check. Compare the notices
with `cmp` if they are updated.
