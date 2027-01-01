# Japanese dictionary data

`packs/ja-jmdict-common.jsonl.gz` is the default Japanese dictionary index. Its UTF-8 JSON Lines records contain:

- `h`: source JMdict entry id
- `k`: written spellings (may be empty)
- `r`: kana readings
- `s`: senses with the original sense number, part-of-speech codes, English glosses, and optional form restrictions and antonym links
- `rk`: optional written-spelling restrictions for particular readings

The pack has 22,685 entries, is 1,054,350 bytes compressed, and expands to 4,054,410 bytes. Load it only when sentence analysis opens. It has no names, pitch accent or examples. The tokenizer supplies the inflected surface, lemma, reading and part of speech. This pack supplies attested spellings, readings and senses.

The [KANJIDIC2 pack](kanjidic-manifest.json) supplies English meanings and Japanese on and kun readings for 3,533 characters in the JMdict spellings. See the [word discovery source audit](word-discovery-sources.md) for coverage and attribution.

## Attribution shown in the app

Display this with dictionary results and link to the source licence page:

> JMdict © Electronic Dictionary Research and Development Group (EDRDG), used under CC BY-SA 4.0. Common entries, English glosses and selected antonym links are included in a compact adapted index from scriptin/jmdict-simplified.

Carry [the bundled notice](NOTICE.txt) with the app distribution. It includes accreditation for the JMdict and KANJIDIC2 packs. The source dictionaries' share-alike terms apply to the adapted data.

## Rebuild

Use the [rebuild instructions](README.md#rebuild) to generate the deterministic JMdict and KANJIDIC2 packs and verify their checksums.

`ja-teaching.json` is an original CC0-1.0 supplement. Records include stable ids, short explanations, formation or headword/POS details, comparisons, and Japanese/English examples. These are teaching notes, separate from JMdict facts. Pass example Japanese text through the app's existing voice path when a learner plays it.
