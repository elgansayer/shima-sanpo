#!/usr/bin/env python3
"""Check the shipped Japanese dictionary indexes and original teaching supplement."""
import gzip
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parent


def load_pack(manifest_path):
    manifest = json.loads((root / manifest_path).read_text(encoding="utf-8"))
    payload = (root / manifest["path"]).read_bytes()
    assert len(payload) == manifest["compressedBytes"]
    assert hashlib.sha256(payload).hexdigest() == manifest["sha256"]
    expanded = gzip.decompress(payload)
    assert len(expanded) == manifest["uncompressedBytes"]
    rows = [json.loads(line) for line in expanded.splitlines()]
    assert len(rows) == manifest["entryCount"]
    print(f"PASS {manifest['id']}: {len(rows)} entries, {len(payload)} compressed bytes")
    return rows


rows = load_pack("manifest.json")
by_id = {row["h"]: row for row in rows}
assert len(by_id) == len(rows)
words = set()
written_characters = set()
for row in rows:
    assert row["h"] and (row["k"] or row["r"]) and row["s"]
    ordinals = [sense["i"] for sense in row["s"]]
    assert ordinals[0] >= 1 and ordinals == sorted(set(ordinals))
    words.update(row["k"] + row["r"])
    written_characters.update("".join(row["k"]))
    for reading, spellings in row.get("rk", {}).items():
        assert reading in row["r"] and set(spellings) <= set(row["k"])
    for sense in row["s"]:
        assert sense["g"]
        assert set(sense.get("k", [])) <= set(row["k"])
        assert set(sense.get("r", [])) <= set(row["r"])
        antonyms = sense.get("a", [])
        assert len({(a["h"], a.get("i"), a.get("k"), a.get("r")) for a in antonyms}) == len(antonyms)
        for antonym in antonyms:
            target = by_id[antonym["h"]]
            assert target["h"] != row["h"]
            assert "i" not in antonym or any(s["i"] == antonym["i"] for s in target["s"])
            assert "k" not in antonym or antonym["k"] in target["k"]
            assert "r" not in antonym or antonym["r"] in target["r"]
assert {"帰る", "かえる", "電話", "でんわ"} <= words

# The homophones 暑い, 熱い and 厚い must keep their own opposites.
assert by_id["1343460"]["s"][0]["a"][0]["k"] == "寒い"
assert by_id["1467720"]["s"][0]["a"][0]["k"] == "冷たい"
assert all("a" not in sense for sense in by_id["1275320"]["s"])
assert by_id["1283190"]["s"][0]["a"] == [{"h": "1434180", "i": 1, "k": "低い"}]

kanji = load_pack("kanjidic-manifest.json")
by_literal = {row["u"]: row for row in kanji}
assert len(by_literal) == len(kanji)
assert set(by_literal) <= written_characters
assert by_literal["学"] == {
    "u": "学", "m": ["study", "learning", "science"], "o": ["ガク"], "k": ["まな.ぶ"],
}
for row in kanji:
    assert len(row["u"]) == 1 and len(row) > 1
    for key, values in row.items():
        if key != "u":
            assert key in ("m", "o", "k") and values and len(set(values)) == len(values)

teaching = json.loads((root / "ja-teaching.json").read_text(encoding="utf-8"))
entries = teaching["entries"]
assert teaching["license"] == "CC0-1.0"
assert len({entry["id"] for entry in entries}) == len(entries)
assert all(entry.get("examples") and all(e.get("ja") and e.get("en") for e in entry["examples"]) for entry in entries)
assert {"〜てから", "〜たら", "〜て", "ね", "〜ている", "に", "で", "は", "が"} <= {
    entry.get("pattern") for entry in entries
}
print(f"PASS original teaching supplement: {len(entries)} entries")
