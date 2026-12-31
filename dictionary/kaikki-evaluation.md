# Kaikki evaluation

Checked Kaikki's postprocessed English-Wiktionary JSONL pages for the 24 study languages in `android/app/src/main/res/values/library_languages.xml` on 2026-12-31. These pages contain English-Wiktionary entries for the named target language, with English glosses. Counts and uncompressed downloadable sizes from each page are below. They are full sense datasets, not small learner-frequency packs. The pages mark these downloads deprecated. The raw data catalogue says each Wiktionary edition is supported separately only for a limited number of editions and calls those extra editions work in progress.

| Study language | Distinct word forms | JSONL size |
| --- | ---: | ---: |
| English | — | — |
| Japanese | 175,524 | 369.6 MB |
| French | 391,323 | 565.5 MB |
| Chinese | 308,751 | 1.1 GB |
| Hindi | 36,106 | 160.6 MB |
| Spanish | 775,464 | 1.0 GB |
| Arabic | 177,029 | 827.9 MB |
| Bengali | 10,101 | 38.5 MB |
| Portuguese | 425,855 | 581.9 MB |
| Indonesian | 35,407 | 66.8 MB |
| Urdu | 9,244 | 37.2 MB |
| German | 353,033 | 1.0 GB |
| Korean | 57,810 | 198.0 MB |
| Italian | 589,642 | 743.3 MB |
| Thai | 17,684 | 48.7 MB |
| Russian | 428,275 | 904.6 MB |
| Turkish | 42,452 | 441.4 MB |
| Vietnamese | 45,519 | 79.6 MB |
| Dutch | 138,944 | 245.3 MB |
| Polish | 176,753 | 855.9 MB |
| Swedish | 304,046 | 343.3 MB |
| Greek | 81,938 | 211.0 MB |
| Swahili | 20,625 | 82.5 MB |
| Ukrainian | 55,939 | 307.8 MB |
| Welsh | 26,707 | 60.0 MB |

All these extracts use English glosses because they come from English Wiktionary. Their page counts and size measurements show broad available coverage, but the source does not provide a reliable common-word ranking. The original full JSONL files are too large for the app. Six extracts were filtered for target-language entries with English glosses, removing form-of-only entries. The generated packs keep part of speech, at most two senses and two glosses per sense, and up to eight selected single-token forms. The Portuguese, Italian and Dutch packs also remove multiword lookup keys and template noise. Italian inflection forms have internal Wiktionary stress marks removed while final lexical accents remain. Source links are reconstructed from headwords and a language section in each manifest. This is broad coverage, not a frequency-ranked learner subset.

| Shipped optional pack | Filtered records | Download size | Expanded size | Raw extract size | Source SHA-256 |
| --- | ---: | ---: | ---: | ---: | --- |
| French → English | 103,458 | 2,576,692 bytes | 10,002,568 bytes | 592,920,809 bytes | `9053b1845fb3e045fa1fbe3f749122fa43e21b49bfa741cadd50255ae6ca0126` |
| Spanish → English | 124,487 | 3,044,083 bytes | 12,000,432 bytes | 1,119,672,965 bytes | `336903d1290968d77bd361c620d7d799ad7a7a9bc6ad353ec35954f2e15fbe6f` |
| German → English | 103,003 | 3,457,883 bytes | 14,169,282 bytes | 1,095,258,648 bytes | `4fb15662a125085e1eb6b533a210b45edcdffa7b8e72e07634f46e1485e4e715` |
| Portuguese → English | 77,075 | 2,168,794 bytes | 8,905,544 bytes | 610,118,098 bytes | `eae83ef2e7a683d60e4171514704b462be08b706381c4065a326f4dfa3614a64` |
| Italian → English | 161,318 | 3,155,479 bytes | 15,800,606 bytes | 779,439,733 bytes | `f112deb9747b7f33f4247da4999dfba0aa739bb4aaff9dd42fdf0615918a9c11` |
| Dutch → English | 68,757 | 1,974,333 bytes | 7,933,542 bytes | 257,235,436 bytes | `6e3335a4bcf9739cae0a7490beb1f31d8e8dcec61475fc701a6cfe63cdd65438` |

The installed Android library languages are English, French, Spanish, Chinese, Hindi, Arabic, Bengali, Portuguese, Indonesian, Urdu, Japanese, German, Korean, Italian, Thai, Russian, Turkish, Vietnamese, Dutch, Polish, Swedish, Greek, Swahili, Ukrainian and Welsh. English has no meaningful English-Wiktionary study-language extract for an English-to-English lookup, so it is not a pack candidate. The other languages' page totals confirm entries and English glosses, but those data have not all been filtered, sampled or validated. Portuguese, Italian and Dutch were downloaded from the dated 2026-10-30 extracts and passed the same row filter as French, Spanish and German. Spot checks cover Portuguese `falar` → `falo`/`falado`, Italian `parlare` → `parlo`/`parlato` (Italian stress accents removed from inflected forms), and Dutch `spreken` → `spreekt`/`gesproken`; the actual six reduced packs pass integrity checks. Chinese, Korean, Thai and other unsupported languages remain available for creation and AI explanation, without a local dictionary claim.

These Kaikki postprocessed downloads are marked deprecated for removal in the future, so exact source hashes and extraction date are recorded in each manifest. Kaikki's current source pages say the data is made available under Wiktionary's CC-BY-SA and GFDL terms. We apply CC BY-SA 4.0 to the adapted data selection, retain notices and a per-headword link, and do not remove attribution. This makes the files reproducible and supports source attribution. It is not a legal review of all source-specific terms. Do not add audio or examples from Wiktionary without checking their separate licenses and attribution.

The Japanese-edition extract (jawiktionary) has 205,088 senses, but is sourced from Japanese-edition Wiktionary and is principally Japanese-language dictionary material. It is not a Japanese-to-English substitute for JMdict. Kaikki's downloadable postprocessed datasets are deprecated. Use a pinned Wiktextract source and build a reproducible filtered derivative if this lane is revisited.

## Source pages

- [Kaikki English-Wiktionary raw data catalogue](https://kaikki.org/dictionary/rawdata.html)
- [Kaikki Japanese entry page](https://kaikki.org/dictionary/Japanese/index.html)
- [Kaikki French entry page](https://kaikki.org/dictionary/French/index.html)
- [Kaikki Spanish entry page](https://kaikki.org/dictionary/Spanish/index.html)
- [Kaikki German entry page](https://kaikki.org/dictionary/German/index.html)
- [Kaikki Japanese-edition index and license](https://kaikki.org/jawiktionary/index.html)
