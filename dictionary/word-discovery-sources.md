# Japanese word discovery sources

## Attribution and coverage

The counts below use the 22,685 entries and 3,548 distinct CJK ideographs in the pinned [common JMdict pack](manifest.json). The upstream archives were checked against their SHA-256 digests before comparing contents.

| Detail | Source and licence | Coverage and use |
| --- | --- | --- |
| Antonyms | JMdict © Electronic Dictionary Research and Development Group (EDRDG), via scriptin/jmdict-simplified, CC BY-SA 4.0. [JMdict format](https://www.edrdg.org/jmdict/jmdict_dtd_h.html), [JSON reference format](https://scriptin.github.io/jmdict-simplified/types/Xref.html), [licence](https://www.edrdg.org/edrdg/licence.html) | The common English source has 492 explicit antonym references across 448 entries. The bundled pack retains 356 references from 329 entries with exactly one valid bundled target after applying the reference's spelling, reading and sense qualifiers. Links retain their source direction. Shared readings and shared kanji stay in their own discovery groups. |
| Counters | The JMdict `ctr` part-of-speech code and English gloss from the same source. [JMdict format](https://www.edrdg.org/jmdict/jmdict_dtd_h.html) | The existing pack contains 165 counter senses across 112 entries. A counter sense can identify the counter and describe what it counts when the source gloss supplies that information. This source has no explicit noun-to-counter links. |
| Kanji meanings and on/kun readings | KANJIDIC2, EDRDG and Jim Breen, via scriptin/jmdict-simplified, CC BY-SA 4.0. [Project and downloads](https://www.edrdg.org/wiki/KANJIDIC_Project.html), [KANJIDIC2 format](https://www.edrdg.org/kanjidic/kanjidic2_dtdh.html), [licence](https://www.edrdg.org/edrdg/licence.html) | The project covers 13,108 JIS kanji. The audited English archive contains 10,384 records. Of the app's 3,548 ideographs, 3,533 have English meanings, 3,490 have on readings, and 3,067 have kun readings. Match by the exact Unicode character and show only the fields present. Preserve okurigana and affix markers. |
| Stroke order | KanjiVG © Ulrich Apel, CC BY-SA 3.0. [Project and attribution](https://kanjivg.tagaini.net/), [coverage](https://kanjivg.tagaini.net/files.html), [SVG format](https://kanjivg.tagaini.net/svg-format.html), [licence](https://creativecommons.org/licenses/by-sa/3.0/) | The main archive contains ordered paths for 3,488 of the app's 3,548 ideographs. The coverage check used exact Unicode filenames and excluded variant forms. Stroke order is deferred. An import should keep the original ordered paths and their licence together, or identify and license any adaptations. A stroke count cannot determine order. |

When an antonym link omits the target reading, discovery displays the first applicable reading in JMdict source order. A link that supplies a reading uses that reading.

Lesson examples come from installed lessons. Discovery keeps the lesson and line identifiers so a learner can return to the source. Playback uses the app's existing lesson voice and cache.

## Audited releases

| Input asset | Size | SHA-256 |
| --- | ---: | --- |
| [JMdict English common, 3.6.2+20261228215504](https://github.com/scriptin/jmdict-simplified/releases/download/3.6.2%2B20261228215504/jmdict-eng-common-3.6.2%2B20261228215504.json.zip) | 1,466,153 bytes | `c4757a2ec83627c30123b2deecdaa4ea3836355794ea820bc524c19e8ce3b4a2` |
| [KANJIDIC2 English, 3.6.2+20261228215504](https://github.com/scriptin/jmdict-simplified/releases/download/3.6.2%2B20261228215504/kanjidic2-en-3.6.2%2B20261228215504.json.zip) | 1,253,439 bytes | `4bf670c32c3a7575857853f70f6c97de4289c53c5d444d45de3d3a4440b601ec` |
| [KanjiVG main, r20260714](https://github.com/KanjiVG/kanjivg/releases/download/r20260714/kanjivg-20260714-main.zip) | 12,650,667 bytes | `b5df6cd2bc249dd49b8041eb99e38ba9f8dc6b9ea57962a80084b4a315d1a7fc` |

The derived JMdict and KANJIDIC2 packs retain CC BY-SA 4.0. See the bundled [attribution and adaptation notice](NOTICE.txt) and [rebuild instructions](README.md). Identify flagged data using the JMdict entry sequence number and, when known, its original one-based sense number. For a kanji record the source identifier is its Unicode character.
