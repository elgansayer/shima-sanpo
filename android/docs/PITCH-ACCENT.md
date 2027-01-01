# Tokyo pitch accent source

The Android word details use cited Tokyo pitch patterns from the [Japanese Wiktionary 2027-01-01 article dump](https://dumps.wikimedia.org/jawiktionary/20270101/jawiktionary-20270101-pages-articles.xml.bz2).
The [`ja-pron` template](https://ja.wiktionary.org/wiki/Template:ja-pron/doc) describes the mora numbering. Its [implementation](https://ja.wiktionary.org/wiki/Module:ja-pron) defaults to Tokyo and applies references and location overrides to individual patterns.

[The bundled TSV](../app/src/main/assets/pitch.tsv) credits Japanese Wiktionary contributors and is a filtered, normalized adaptation under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Each row's spelling identifies its source article at `https://ja.wiktionary.org/wiki/{URL-encoded spelling}` and its contributor history. Word details link to that article. These credits follow the [Wikimedia terms for reuse](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use#7._Licensing_of_Content).

The source dump is 98,383,744 bytes. Its SHA-256 is `a994776d3817bb29b6e6b80ad912a9263a49535d7b63b78579db61faf4e841a2`. Its SHA-1 matches the [published Wikimedia checksum](https://dumps.wikimedia.org/jawiktionary/20270101/jawiktionary-20270101-sha1sums.txt), `6cc7d3989683a8d16f2a37730bfa49c947c34324`.

The offline TSV is 8,156 bytes before APK compression. It covers **346 of 5,665 distinct course spelling and reading pairs (6.11%)**, including 32 with multiple patterns. The denominator combines `data/words.json` and `data/extra_words.json`.

The extractor requires the article spelling and normalized kana reading to match together. It preserves each numeric drop or documented single-phrase equivalent for which the source cites a recognized dictionary. It omits the pair when the matching pronunciation records conflict, qualify a sense, or leave a listed Tokyo variant uncited. It skips location overrides, unsupported template syntax and missing pairs. A citation means Wiktionary names a reference for the pattern. The original dictionary editions have not been checked independently. The TSV contains only spelling, reading and drop positions. A zero represents a flat pattern and a positive number identifies the last mora before the drop.

## Reproduce from the repository root

```sh
dump=/path/to/jawiktionary-20270101-pages-articles.xml.bz2
sha256sum "$dump"
python3 android/tools/build_pitch.py "$dump" android/app/src/main/assets/pitch.tsv
python3 -m unittest discover -s android/tools -p test_build_pitch.py
```
