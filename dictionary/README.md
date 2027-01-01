# Offline dictionary assets

`packs/ja-jmdict-common.jsonl.gz` is the default Japanese dictionary index. Its UTF-8 JSON Lines records have this compact schema:

- `h`: source JMdict entry id
- `k`: written spellings (may be empty)
- `r`: kana readings, retaining kana-only entries and reading variants
- `s`: senses with the original 1-based sense number `i`, part-of-speech codes `p`, and English glosses `g`. Optional `k` and `r` arrays restrict the sense to the listed spellings and readings. Optional `a` lists attested antonyms with target JMdict entry ID `h` and any available spelling `k`, reading `r`, and sense number `i`.
- `rk`: optional reading-to-spelling restrictions. An empty array marks a kana-only reading. A reading absent from this map can pair with any of the entry's written spellings.

The pack has 22,685 entries, is 1,054,350 bytes compressed, and expands to 4,054,410 bytes. It is meant to load lazily when the learner opens sentence analysis. It has no names, pitch accent or example sentences. A tokenizer provides the inflected surface, lemma, reading and part of speech. This pack supplies attested lookup spellings, readings and senses. Unknown tokens stay intact.

`packs/ja-kanjidic2-common.jsonl.gz` contains 3,533 kanji records and is 100,176 bytes compressed. Each record has the literal character `u` and optional arrays of English meanings `m`, on readings `o`, and kun readings `k`. These lists describe the character independently of the word reading and gloss. See the [word discovery source audit](word-discovery-sources.md) for coverage by field.

## Attribution shown in the app

Display this near JMdict results, with a link to the source/licence page:

> JMdict © Electronic Dictionary Research and Development Group (EDRDG), used under CC BY-SA 4.0. Common entries, English glosses and selected antonym links are included in a compact adapted index from scriptin/jmdict-simplified.

Display the KANJIDIC2 source alongside kanji details.

> KANJIDIC2 © Electronic Dictionary Research and Development Group and Jim Breen, used under CC BY-SA 4.0. This subset includes English meanings and Japanese on and kun readings from scriptin/jmdict-simplified.

The app distribution and this directory must carry `NOTICE.txt`. Keep the adaptation description, source version, source URL, source licence URL, and generated pack checksum in the manifest. The source dictionary's share-alike terms apply to the adapted dictionary data. This notice is not a legal review.

## Rebuild

Download and verify the source archives from [the JMdict manifest](manifest.json) and [the KANJIDIC2 manifest](kanjidic-manifest.json). Rebuild both packs using their local paths.

```sh
python3 dictionary/build_jmdict.py /path/to/jmdict-eng-common.zip dictionary/packs/ja-jmdict-common.jsonl.gz \
  --kanjidic-source /path/to/kanjidic2-en.zip \
  --kanjidic-output dictionary/packs/ja-kanjidic2-common.jsonl.gz
python3 dictionary/verify_jmdict.py
```

The JMdict build keeps common entries with English glosses, their form restrictions and antonyms with a uniquely resolved bundled target. For KANJIDIC2 it keeps only literal characters occurring in a bundled JMdict spelling. Both outputs are deterministic. The verifier checks their sizes and SHA-256 digests against the manifests.


`ja-teaching.json` is an original CC0-1.0 teaching supplement. Its `entries` contain stable `id`, `kind`, `pattern` or `headword`, a short `explanation`, a `contrast`, and `examples` arrays with `ja` and `en` strings. Word entries also contain `reading` and `pos`, while grammar entries can include `formation`. These are teaching notes, not JMdict senses. The examples are original and can be passed to the app's existing Japanese voice path when an example is played. Do not label these authored explanations as dictionary facts.

## Optional Kaikki packs

The `fr`, `es`, `de`, `pt`, `it`, and `nl` packs are optional English-gloss lookup packs. Each compressed JSONL record has `w` (single-token headword), `p` (part of speech), `f` (up to eight selected single-token inflected forms), and `s` (up to two senses with at most two glosses each). Source URLs are reconstructed from `w` and the `sourceUrlTemplate` in each manifest. These are derived from Kaikki's English-Wiktionary extracts. They include a broad headword set rather than claiming frequency-ranked common vocabulary. No examples are included. The official postprocessed downloads range from 245 MB to 1.1 GB; the reduced packs are 1.97–3.46 MB compressed and 7.9–15.8 MB expanded. Filtering removes form-of senses, multiword lookup keys, template noise, long gloss lists, excess inflections and unrelated fields. Italian wiktionary stress marks are removed from internal inflected vowels; final lexical accents are retained. Manifests record exact raw-source and output hashes and sizes.

Dictionary pack data is loaded on demand. Parse it as a stream into a persistent local index or an equivalent bounded-memory lookup structure. Do not read the whole expanded JSONL into an in-memory object at app startup. Present dictionary availability separately from AI explanation availability.

For Kaikki-derived results, reconstruct the source page from the selected headword and `sourceUrlTemplate`, and show the link with this text: `Derived from Wiktionary content extracted by Kaikki/Wiktextract. Changes: retained target-language single-token headwords, part of speech, selected English glosses and inflection forms; removed form-of senses, multiword lookup keys, template noise and other metadata. Licensed under CC BY-SA 4.0. Wiktionary content is also available under GFDL; see the source terms.` Include links to the [Wikimedia Terms of Use](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use#7._Licensing_of_Content) and [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
