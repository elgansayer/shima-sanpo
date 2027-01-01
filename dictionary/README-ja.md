# Japanese dictionary data

`packs/ja-jmdict-common.jsonl.gz` is the default Japanese dictionary index. Its UTF-8 JSON Lines records contain:

- `h`: source JMdict entry id
- `k`: written spellings (may be empty)
- `r`: kana readings
- `s`: senses, each with `p` (JMdict part-of-speech codes) and `g` (English gloss strings)

The pack has 22,685 entries, is 1,019,395 bytes compressed, and expands to 3,779,015 bytes. Load it only when sentence analysis opens. It does not include names, pitch accent or examples. The tokenizer must provide the inflected surface, lemma, reading and POS. This pack supplies attested spellings, readings and senses. Keep unknown tokens intact and do not assign invented dictionary senses.

## Attribution shown in the app

Display this with dictionary results and link to the source licence page:

> Dictionary data: JMdict © Electronic Dictionary Research and Development Group (EDRDG), used under CC BY-SA 4.0. Common entries and English glosses are included in a compact adapted index. Source: scriptin/jmdict-simplified.

Carry `NOTICE-jmdict.txt` with the app distribution. The source dictionary's share-alike terms apply to the adapted data. This notice is not a legal review.

## Rebuild

Download the `jmdict-eng-common-3.6.2+20261228215504.json.zip` asset from `manifest.json`, then run:

```sh
python3 dictionary/build_jmdict.py /path/to/source.zip dictionary/packs/ja-jmdict-common.jsonl.gz
```

The build drops fields outside spelling, reading, English senses and POS, omits entries without an English gloss, and keeps all common entries with those fields. Output is deterministic. Verify the generated file against the source and output hashes in the manifest.

`ja-teaching.json` is an original CC0-1.0 supplement. Records include stable ids, short explanations, formation or headword/POS details, comparisons, and Japanese/English examples. These are teaching notes, separate from JMdict facts. Pass example Japanese text through the app's existing voice path when a learner plays it.
