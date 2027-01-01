#!/usr/bin/env python3
"""Check the shipped JMdict index and original Japanese teaching supplement."""
import gzip
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parent
manifest = json.loads((root / "manifest.json").read_text(encoding="utf-8"))
path = root / manifest["path"]
payload = path.read_bytes()
assert len(payload) == manifest["compressedBytes"]
assert hashlib.sha256(payload).hexdigest() == manifest["sha256"]
count = 0
expanded = 0
words = set()
with gzip.open(path, "rb") as stream:
    for line in stream:
        expanded += len(line)
        row = json.loads(line)
        assert row["h"] and (row["k"] or row["r"]) and row["s"]
        assert all(sense["g"] for sense in row["s"])
        words.update(row["k"] + row["r"])
        count += 1
assert count == manifest["entryCount"]
assert expanded == manifest["uncompressedBytes"]
assert {"帰る", "かえる", "電話", "でんわ"} <= words

teaching = json.loads((root / "ja-teaching.json").read_text(encoding="utf-8"))
entries = teaching["entries"]
assert teaching["license"] == "CC0-1.0"
assert len({entry["id"] for entry in entries}) == len(entries)
assert all(entry.get("examples") and all(e.get("ja") and e.get("en") for e in entry["examples"]) for entry in entries)
assert {"〜てから", "〜たら", "〜て", "ね", "〜ている", "に", "で", "は", "が"} <= {
    entry.get("pattern") for entry in entries
}
print(f"PASS JMdict: {count} entries, {len(payload)} compressed bytes")
print(f"PASS original teaching supplement: {len(entries)} entries")
