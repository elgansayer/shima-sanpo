#!/usr/bin/env python3
"""Build the bundled common Japanese JMdict index from scriptin's pinned JSON."""
import gzip
import json
import sys
import zipfile
from pathlib import Path

source = Path(sys.argv[1])
output = Path(sys.argv[2])
if source.suffix == ".zip":
    with zipfile.ZipFile(source) as archive:
        with archive.open(archive.namelist()[0]) as data:
            obj = json.load(data)
else:
    obj = json.loads(source.read_text(encoding="utf-8"))
rows = []
for word in obj["words"]:
    kanji = [x["text"] for x in word.get("kanji", [])]
    kana = [x["text"] for x in word.get("kana", [])]
    senses = []
    for sense in word.get("sense", []):
        glosses = [g["text"] for g in sense.get("gloss", []) if g.get("lang") == "eng"]
        if not glosses:
            continue
        senses.append({"p": sense.get("partOfSpeech", []), "g": glosses})
    if senses:
        rows.append({"h": word["id"], "k": kanji, "r": kana, "s": senses})
rows.sort(key=lambda row: (row["k"] + row["r"])[0])
output.parent.mkdir(parents=True, exist_ok=True)
with output.open("wb") as raw:
    with gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0, compresslevel=9) as stream:
        for row in rows:
            stream.write((json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n").encode())
print(f"{len(rows)} entries, {output.stat().st_size} bytes")
