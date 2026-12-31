#!/usr/bin/env python3
"""Reduce one Kaikki English-Wiktionary language JSONL extract to lookup rows."""
import gzip
import json
import sys
import re
from pathlib import Path

if len(sys.argv) != 5:
    raise SystemExit("usage: build_kaikki.py SOURCE.jsonl LANGUAGE_CODE LANGUAGE_NAME OUTPUT.jsonl.gz")
source = Path(sys.argv[1])
language_code, language_name = sys.argv[2:4]
output = Path(sys.argv[4])
count = 0
legacy_form_order = language_code in {"fr", "es", "de"}

def form_rank(tags):
    tags = set(tags)
    if {"archaic", "obsolete", "dialectal", "regional", "subjunctive", "conditional"}.intersection(tags):
        return 20
    if {"first-person", "present"} <= tags:
        return 0
    if {"third-person", "present"} <= tags:
        return 1
    if "participle" in tags:
        return 2
    if "past" in tags or "preterite" in tags:
        return 3
    if "gerund" in tags:
        return 4
    if "plural" in tags:
        return 5
    if "infinitive" in tags or "canonical" in tags:
        return 20
    return 10

def surface_form(value):
    if language_code != "it":
        return value
    accents = {"à":"a", "è":"e", "é":"e", "ì":"i", "ò":"o", "ù":"u", "À":"A", "È":"E", "É":"E", "Ì":"I", "Ò":"O", "Ù":"U"}
    final_accent = value[-1] in accents
    body = value[:-1] if final_accent else value
    return "".join(accents.get(char, char) for char in body) + (value[-1] if final_accent else "")

with source.open("r", encoding="utf-8") as input_file, output.open("wb") as raw:
    with gzip.GzipFile(filename="", fileobj=raw, mode="wb", mtime=0, compresslevel=9) as stream:
        for line in input_file:
            item = json.loads(line)
            if item.get("lang_code") != language_code:
                continue
            senses = []
            for sense in item.get("senses", []):
                if sense.get("form_of") or "form-of" in sense.get("tags", []):
                    continue
                glosses = [g for g in sense.get("glosses", []) if isinstance(g, str) and g.strip()]
                if glosses:
                    senses.append([g[:160] for g in glosses[:2]])
                if len(senses) == 2:
                    break
            if not senses:
                continue
            word = item.get("word")
            if not isinstance(word, str) or not word.strip() or (not legacy_form_order and re.search(r"\s", word)):
                continue
            selected = []
            for order, form in enumerate(item.get("forms", [])):
                form_tags = form.get("tags", [])
                spelling = form.get("form")
                if (
                    isinstance(spelling, str)
                    and spelling
                    and not {"table-tags", "inflection-template"}.intersection(form_tags)
                    and not {"auxiliary", "class", "multiword-construction"}.intersection(form_tags)
                    and not re.search(r"\s", spelling)
                    and not any(0x0250 <= ord(char) <= 0x02FF for char in spelling)
                ):
                    if not legacy_form_order:
                        spelling = surface_form(spelling)
                    if spelling and (legacy_form_order or spelling != word) and spelling not in [row[2] for row in selected]:
                        selected.append(((order, order) if legacy_form_order else (form_rank(form_tags), order), order, spelling))
                    if legacy_form_order and len(selected) == 8:
                        break
            forms = [row[2] for row in sorted(selected, key=lambda row: row[0])[:8]]
            row = {
                "w": word,
                "p": item.get("pos", ""),
                "f": forms,
                "s": senses,
            }
            stream.write((json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n").encode())
            count += 1
print(f"{language_code}: {count} headwords")
