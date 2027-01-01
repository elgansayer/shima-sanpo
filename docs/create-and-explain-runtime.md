# Create and explain runtime notes

## Android local analysis

Japanese analysis uses the existing `com.atilika.kuromoji:kuromoji-ipadic:0.9.0` dependency. Its packaged artifact is about 12.7 MB. The repository already ships `android/app/src/main/assets/licences/kuromoji.txt` with the Atilika, IPADIC, NAIST, ICOT, and Apache notices. Android retains the 1,019,395-byte gzip under a `.data` suffix because AAPT otherwise expands and strips `.gz` assets. The analyzer accepts either form and lazily loads the common JMdict index off the UI thread on first Japanese analysis.

The bundled `dictionary/packs/ja-jmdict-common.jsonl.gz` contains 22,685 common entries. It is 1,019,395 bytes compressed and 3,779,015 bytes expanded. The data is adapted from `scriptin/jmdict-simplified` and licensed CC BY-SA 4.0. App attribution and the upstream licence link appear with dictionary-backed word details. The pack has readings, English glosses, and POS, with no named-entity coverage, examples, or pitch accent. Kuromoji supplies token boundaries, inflections, readings, and token POS. Grammar rules and generated explanations have distinct source labels. Unknown tokens remain part of the source sentence.

A host JVM load measurement was 255 ms; it does not represent Android latency or memory. On an API 37 AVD, the gzip index load took 919 ms and five sentence analyses took 3 ms. A Java-plus-native whole-process heap delta was 50,859,168 B; this process-wide measurement is noisy and is not an isolated analyzer peak-memory result. `JapaneseAnalysisDeviceTest` checks `帰ったら電話してね`, a name, an inflection, punctuation, particles, and lexical lookalikes.

## Optional offline dictionaries

These English-gloss study-language packs are shipped as optional downloads; the
shared registry is the source for both Android and web availability.

| Study language | Entries | Compressed | Expanded |
| --- | ---: | ---: | ---: |
| French | 103,458 | 2,576,692 B | 10,002,568 B |
| Spanish | 124,487 | 3,044,083 B | 12,000,432 B |
| German | 103,003 | 3,457,883 B | 14,169,282 B |
| Portuguese | 77,075 | 2,168,794 B | 8,905,544 B |
| Italian | 161,318 | 3,155,479 B | 15,800,606 B |
| Dutch | 68,757 | 1,974,333 B | 7,933,542 B |

The Android store loads supported entries from the bundled registry and manifests, verifies exact compressed length and SHA-256, applies the manifest expanded-byte ceiling while streaming JSONL rows, verifies row count, and builds an indexed SQLite file under `noBackupFilesDir`. Its lookup path stays on disk. Removing a pack deletes that database. French, Spanish, German, Portuguese, Italian, and Dutch text uses the platform `BreakIterator` for selectable surface spans and consults an installed matching English-gloss pack. Unsupported language pairs remain eligible for the AI explanation path and manual entry.

Kaikki English-Wiktionary rows retain a headword, POS, forms, and English glosses. Direct article links are derived using the documented target-language section. Results and controls link to the Kaikki source index, CC BY-SA 4.0 licence, and Wikimedia terms. Pack manifests record source dates, hashes, counts, and sizes. The optional files are not copied into the Android APK.

## AI explanation and local data

Android calls the selected AI service through `AiHelper.ask`. Existing per-service consent and credential checks run before transport. Changing service, key, server, or consent cancels an active request. The user payload has only the selected sentence, study-language tag, meaning-language tag, and optional meaning supplied for that sentence. It is limited to 1,200 characters and preserves source offsets. The response uses strict JSON fields for natural meaning, sentence structure, grammar points, register, and ambiguity. Grammar point ranges must equal the exact source substring and may not split a UTF-16 surrogate pair.

Sentence explanations are cached in a bounded, atomically replaced JSON file under Android `noBackupFilesDir`, keyed by sentence, both languages, supplied meaning, provider context when available, and cache version. Corrupt cache data is treated as a miss and replaced on the next valid write. Token spans have a separate disposable cache with sentence, languages, and analysis version in the key. Optional Kaikki tokens use the pack SHA as analysis version. No analysis metadata is written to Island Pack or Anki data. Reader details return to the same line and resume the same playback cue only when that cue remained paused and unchanged.

The web module exposes the same sentence-analysis model and uses CacheStorage for optional dictionaries. It verifies a pack digest before indexing and clears cached sentence analysis when a dictionary is installed or removed. Create and reader explanations share the site’s IndexedDB analysis store under a versioned key containing sentence, study language, meaning language, supplied meaning, and local-analysis version; the store is bounded to 128 records. Draft and island persistence use the existing local storage / Island Pack paths, while playback uses the existing audio path. AI calls need network access; cached explanations and manual editing remain usable offline.

## Web provider and privacy

Web sentence explanations use Gemini only. Create prompts for the selected line, language pair, and optional supplied meaning; the bulk action explicitly names the total line count and distinguishes uncached requests from local cache hits. The island reader also asks for confirmation before sending. The Gemini key is held only in page memory for the current session and is not saved in drafts, backups, or island exports. Web callers send only the sentence, study-language tag, meaning-language tag, and supplied meaning when non-empty. Provider calls require a configured key and network access. Dictionary lookup and manual editing do not depend on Gemini.

## Verification limits

Focused core tests parse the actual JMdict and French Kaikki packs. Android unit fixtures install and query all six Kaikki packs through a fake transport, remove their SQLite indexes, and reject a changed digest. The app panel fixture covers keyboard semantics, failure and retry, stale in-flight replies, cancellation, translation visibility, and bulk line count. The all-language install tests and full connected suite are present, with current results recorded in the PR verification receipt.

No configured-provider smoke test is recorded. Provider credentials were not inspected or set during deterministic test runs.

## Source and licence references

- Japanese compact index: [dictionary/packs/ja-jmdict-common.jsonl.gz](../dictionary/packs/ja-jmdict-common.jsonl.gz); attribution and redistribution terms: [dictionary/NOTICE.txt](../dictionary/NOTICE.txt) and [EDRDG licence](https://www.edrdg.org/edrdg/licence.html).
- Optional Kaikki pack registry and manifests: [dictionary/packs/index.json](../dictionary/packs/index.json) and the per-language `*-kaikki-en.manifest.json` files in that directory. Filtering and validation are documented by [dictionary/NOTICE.txt](../dictionary/NOTICE.txt); Wiktionary content is CC BY-SA 4.0 and subject to [Wikimedia terms](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use).
- Kuromoji/IPADIC notices: [Android bundled licence file](../android/app/src/main/assets/licences/kuromoji.txt).
