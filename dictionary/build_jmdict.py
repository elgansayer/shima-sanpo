#!/usr/bin/env python3
"""Build the bundled Japanese dictionary indexes from scriptin's pinned JSON."""
import argparse
import gzip
import json
import zipfile
from collections import defaultdict
from pathlib import Path


def read_source(source):
    if source.suffix == ".zip":
        with zipfile.ZipFile(source) as archive:
            name, = (name for name in archive.namelist() if name.endswith(".json"))
            with archive.open(name) as data:
                return json.load(data)
    return json.loads(source.read_text(encoding="utf-8"))


def write_rows(output, rows):
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("wb") as raw:
        with gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0, compresslevel=9) as stream:
            for row in rows:
                stream.write((json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n").encode())
    print(f"{len(rows)} entries, {output.stat().st_size} bytes in {output.name}")


def jmdict_row(word):
    kanji = [form["text"] for form in word["kanji"]]
    kana = [form["text"] for form in word["kana"]]
    restrictions = {
        form["text"]: form["appliesToKanji"]
        for form in word["kana"]
        if "*" not in form["appliesToKanji"]
    }
    senses = []
    for ordinal, sense in enumerate(word["sense"], start=1):
        glosses = [gloss["text"] for gloss in sense["gloss"] if gloss["lang"] == "eng"]
        if not glosses:
            continue
        record = {"i": ordinal, "p": sense["partOfSpeech"], "g": glosses}
        for key, field in (("k", "appliesToKanji"), ("r", "appliesToKana")):
            if "*" not in sense[field]:
                record[key] = sense[field]
        senses.append(record)
    row = {"h": word["id"], "k": kanji, "r": kana, "s": senses}
    if restrictions:
        row["rk"] = restrictions
    return row


def sense_matches(row, sense, spelling, reading):
    for kana in [reading] if reading else row["r"]:
        if kana not in row["r"] or kana not in sense.get("r", row["r"]):
            continue
        applicable = row.get("rk", {}).get(kana, row["k"])
        allowed = sense.get("k", row["k"])
        if spelling is not None:
            if spelling in applicable and spelling in allowed:
                return True
        elif any(kanji in allowed for kanji in applicable):
            return True
        elif not applicable and "k" not in sense:
            return True
    return False


def antonym_target(source_id, ref, by_form, by_id):
    # References can contain a form, a reading and/or a one-based sense number.
    form, *qualifiers = ref
    reading = next((item for item in qualifiers if isinstance(item, str)), None)
    ordinal = next((item for item in qualifiers if isinstance(item, int)), None)
    matches = []
    for target_id in by_form.get(form, ()):
        row = by_id[target_id]
        spelling = form if form in row["k"] else None
        target_reading = reading if spelling else form
        if reading is not None and spelling is None:
            continue
        matched_sense = any(
            (ordinal is None or sense["i"] == ordinal) and sense_matches(row, sense, spelling, target_reading)
            for sense in row["s"]
        )
        if not matched_sense:
            continue
        target = {"h": target_id}
        if ordinal is not None:
            target["i"] = ordinal
        if spelling is not None:
            target["k"] = spelling
        if target_reading is not None:
            target["r"] = target_reading
        matches.append(target)
    return matches[0] if len(matches) == 1 and matches[0]["h"] != source_id else None


def build_jmdict(source):
    words = {word["id"]: word for word in source["words"]}
    by_id = {entry_id: jmdict_row(word) for entry_id, word in words.items()}
    by_id = {entry_id: row for entry_id, row in by_id.items() if row["s"]}
    by_form = defaultdict(set)
    for entry_id, row in by_id.items():
        for form in row["k"] + row["r"]:
            by_form[form].add(entry_id)
    for entry_id, row in by_id.items():
        for sense in row["s"]:
            source_sense = words[entry_id]["sense"][sense["i"] - 1]
            targets = []
            for ref in source_sense["antonym"]:
                target = antonym_target(entry_id, ref, by_form, by_id)
                if target and target not in targets:
                    targets.append(target)
            if targets:
                sense["a"] = targets
    return sorted(by_id.values(), key=lambda row: (row["k"] + row["r"])[0])


def build_kanjidic(source, word_rows):
    literals = {char for row in word_rows for spelling in row["k"] for char in spelling}
    rows = []
    for char in source["characters"]:
        if char["literal"] not in literals or not char["readingMeaning"]:
            continue
        groups = char["readingMeaning"]["groups"]
        meanings = (
            meaning["value"] for group in groups for meaning in group["meanings"] if meaning["lang"] == "en"
        )
        readings = [reading for group in groups for reading in group["readings"]]
        row = {"u": char["literal"]}
        for key, values in (
            ("m", meanings),
            ("o", (reading["value"] for reading in readings if reading["type"] == "ja_on")),
            ("k", (reading["value"] for reading in readings if reading["type"] == "ja_kun")),
        ):
            if unique := list(dict.fromkeys(values)):
                row[key] = unique
        if len(row) > 1:
            rows.append(row)
    return sorted(rows, key=lambda row: row["u"])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--kanjidic-source", type=Path)
    parser.add_argument("--kanjidic-output", type=Path)
    args = parser.parse_args()
    if bool(args.kanjidic_source) != bool(args.kanjidic_output):
        parser.error("provide both --kanjidic-source and --kanjidic-output")
    rows = build_jmdict(read_source(args.source))
    write_rows(args.output, rows)
    if args.kanjidic_source:
        write_rows(args.kanjidic_output, build_kanjidic(read_source(args.kanjidic_source), rows))


if __name__ == "__main__":
    main()
