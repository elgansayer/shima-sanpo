# Offline dictionary assets

`packs/ja-jmdict-common.jsonl.gz` is the default Japanese dictionary index. Its UTF-8 JSON Lines records have this compact schema:

- `h`: source JMdict entry id
- `k`: written spellings (may be empty)
- `r`: kana readings, retaining kana-only entries and reading variants
- `s`: senses, each containing `p` (JMdict part-of-speech codes) and `g` (English gloss strings)

The pack has 22,685 entries, is 1,019,395 bytes compressed, and expands to 3,779,015 bytes. It is meant to load lazily when the learner opens sentence analysis. Do not eagerly retain the entire expanded corpus at app start. It has no names, pitch accent or example sentences. A tokenizer must provide the inflected surface, lemma, reading and POS; this pack supplies attested lookup spellings, readings and senses. Unknown tokens stay intact and are not assigned invented dictionary senses.

## Attribution shown in the app

Display this near JMdict results, with a link to the source/licence page:

> Dictionary data: JMdict © Electronic Dictionary Research and Development Group (EDRDG), used under CC BY-SA 4.0. Common entries and English glosses are included in a compact adapted index. Source: scriptin/jmdict-simplified.

The app distribution and this directory must carry `NOTICE.txt`. Keep the adaptation description, source version, source URL, source licence URL, and generated pack checksum in the manifest. The source dictionary's share-alike terms apply to the adapted dictionary data. This notice is not a legal review.

## Rebuild

The generated pack comes from the pinned common-only JMdict file distributed by scriptin/jmdict-simplified. Download the `jmdict-eng-common-3.6.2+20261228215504.json.zip` release asset from the URL in `manifest.json`, then run:

```sh
python3 dictionary/build_jmdict.py /path/to/source.zip dictionary/packs/ja-jmdict-common.jsonl.gz
```

The build drops fields outside spelling, reading, English senses and POS, and omits entries with no English gloss. It keeps all common entries with these fields, not just a hand-picked vocabulary list. Output is deterministic. Verify the resulting SHA-256 against `manifest.json`.


`ja-teaching.json` is an original CC0-1.0 teaching supplement. Its `entries` contain stable `id`, `kind`, `pattern` or `headword`, a short `explanation`, a `contrast`, and `examples` arrays with `ja` and `en` strings. Word entries also contain `reading` and `pos`, while grammar entries can include `formation`. These are teaching notes, not JMdict senses. The examples are original and can be passed to the app's existing Japanese voice path when an example is played. Do not label these authored explanations as dictionary facts.

## Optional Kaikki packs

The `fr`, `es`, `de`, `pt`, `it`, and `nl` packs are optional English-gloss lookup packs. Each compressed JSONL record has `w` (single-token headword), `p` (part of speech), `f` (up to eight selected single-token inflected forms), and `s` (up to two senses with at most two glosses each). Source URLs are reconstructed from `w` and the `sourceUrlTemplate` in each manifest. These are derived from Kaikki's English-Wiktionary extracts. They include a broad headword set rather than claiming frequency-ranked common vocabulary. No examples are included. The official postprocessed downloads range from 245 MB to 1.1 GB; the reduced packs are 1.97–3.46 MB compressed and 7.9–15.8 MB expanded. Filtering removes form-of senses, multiword lookup keys, template noise, long gloss lists, excess inflections and unrelated fields. Italian wiktionary stress marks are removed from internal inflected vowels; final lexical accents are retained. Manifests record exact raw-source and output hashes and sizes.

Dictionary pack data is loaded on demand. Parse it as a stream into a persistent local index or an equivalent bounded-memory lookup structure. Do not read the whole expanded JSONL into an in-memory object at app startup. Present dictionary availability separately from AI explanation availability.

For Kaikki-derived results, reconstruct the source page from the selected headword and `sourceUrlTemplate`, and show the link with this text: `Derived from Wiktionary content extracted by Kaikki/Wiktextract. Changes: retained target-language single-token headwords, part of speech, selected English glosses and inflection forms; removed form-of senses, multiword lookup keys, template noise and other metadata. Licensed under CC BY-SA 4.0. Wiktionary content is also available under GFDL; see the source terms.` Include links to the [Wikimedia Terms of Use](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use#7._Licensing_of_Content) and [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
