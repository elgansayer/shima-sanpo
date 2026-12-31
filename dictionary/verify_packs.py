#!/usr/bin/env python3
"""Check bundled dictionary pack hashes, counts, and minimally useful records."""
import gzip
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parent
index = json.loads((root / "packs/index.json").read_text(encoding="utf-8"))
assert index.get("schemaVersion") == 1
listed = index.get("packs")
assert isinstance(listed, list) and listed
assert all(isinstance(row.get("studyLanguage"), str) and row.get("studyLanguage") for row in listed)
assert all(row.get("meaningLanguage") == "en" for row in listed)
assert all(Path(row.get("manifest", "")).name == row.get("manifest") for row in listed)
languages = [row["studyLanguage"] for row in listed]
manifest_names = [row["manifest"] for row in listed]
assert len(languages) == len(set(languages)), "duplicate study languages in packs/index.json"
assert len(manifest_names) == len(set(manifest_names)), "duplicate manifests in packs/index.json"
assert set(manifest_names) == {path.name for path in (root / "packs").glob("*.manifest.json")}, "pack index and manifests differ"
manifests = [(root / "packs" / row["manifest"], row) for row in listed] + [(root / "manifest.json", None)]
fixtures = {
    "fr": ("chat", "parler", {"parle", "parlé"}),
    "es": ("casa", "hablar", {"hablo", "hablado"}),
    "de": ("Haus", "sprechen", {"spricht", "sprach", "gesprochen"}),
    "pt": ("casa", "falar", {"falo", "falado"}),
    "it": ("casa", "parlare", {"parlo", "parlato"}),
    "nl": ("huis", "spreken", {"spreekt", "gesproken"}),
}
fixture_hits = {language: {"noun": False, "verb": False} for language in fixtures}
for manifest_path, registry_row in manifests:
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if registry_row:
        assert manifest["studyLanguage"] == registry_row["studyLanguage"]
        assert manifest["meaningLanguage"] == registry_row["meaningLanguage"]
    path = root / manifest["path"]
    payload = path.read_bytes()
    assert len(payload) == manifest["compressedBytes"], path
    assert hashlib.sha256(payload).hexdigest() == manifest["sha256"], path
    count = 0
    expanded = 0
    with gzip.open(path, "rb") as stream:
        for line in stream:
            expanded += len(line)
            row = json.loads(line)
            if manifest["id"] == "ja-jmdict-common":
                assert row["h"] and row["k"] + row["r"] and row["s"]
            else:
                assert row["w"] and row["p"] and row["s"]
                assert len(row["f"]) <= 8 and len(row["f"]) == len(set(row["f"]))
                assert all(len(sense) <= 2 for sense in row["s"])
                assert all(len(gloss) <= 160 for sense in row["s"] for gloss in sense)
                language = manifest["studyLanguage"]
                if language in fixtures:
                    noun, verb, forms = fixtures[language]
                    if row["w"] == noun and row["p"] == "noun":
                        fixture_hits[language]["noun"] = True
                    if row["w"] == verb and row["p"] == "verb" and forms <= set(row["f"]):
                        fixture_hits[language]["verb"] = True
            count += 1
    assert count == manifest["entryCount"], (path, count)
    if "uncompressedBytes" in manifest:
        assert expanded == manifest["uncompressedBytes"], (path, expanded)
    print(f"PASS {manifest['id']}: {count} records, {len(payload)} compressed bytes")

for language, hits in fixture_hits.items():
    assert hits["noun"] and hits["verb"], (language, hits)
    print(f"PASS {language} noun/verb and inflection fixtures")

teaching = json.loads((root / "ja-teaching.json").read_text(encoding="utf-8"))
assert teaching["schemaVersion"] == 1
entries = teaching["entries"]
assert len({entry["id"] for entry in entries}) == len(entries)
assert all(entry.get("examples") and all(item.get("ja") and item.get("en") for item in entry["examples"]) for entry in entries)
required = {"〜てから", "〜たら", "〜て", "ね", "〜ている", "に", "で", "は", "が"}
assert required <= {entry.get("pattern") for entry in entries}
print(f"PASS original Japanese teaching: {len(entries)} entries")
