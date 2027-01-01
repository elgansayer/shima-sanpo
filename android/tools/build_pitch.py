"""Extract cited Tokyo accent patterns for the course's spelling and reading pairs."""

import argparse
import bz2
from collections import defaultdict
import json
from pathlib import Path
import re
import unicodedata
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[2]
KANA = re.compile(r"[ぁ-ゖー]+")
SMALL_KANA = "ぁぃぅぇぉゃゅょゎ"
JAPANESE = {"日本語", "{{ja}}", "{{L|ja}}"}
HEADING = re.compile(r"^==(?!=)\s*([^\n]+?)\s*(?<![=])==\s*$", re.MULTILINE)
TEMPLATE_START = re.compile(r"\{\{\s*ja-pron(?=\s*[|}])")
TEMPLATE = re.compile(TEMPLATE_START.pattern + r"(?:\s*\|([^{}]*))?\s*}}")
ACCENT_PARAM = re.compile(r"(?:acc|accent)([2-9]|[1-9]\d+)?(_ref|_loc|_note)?")
# Bibliographic codes recognized by Module:ja-pron. JAC is a secondary app source.
REFERENCES = {
    "DJR", "DJR1", "DJR2", "DJR3", "DJR4", "DJS", "DJS2", "NHK", "NHK16",
    "NKD2", "NKD2P", "SMK2", "SMK5", "SMK7", "SMK8", "SMKA2", "SKK8", "ZAJ", "JEL",
}


def reading(text):
    text = unicodedata.normalize("NFKC", text.strip())
    return "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in text)


def mora_count(kana):
    if not KANA.fullmatch(kana) or kana[0] in SMALL_KANA + "ー":
        return 0
    return sum(c not in SMALL_KANA for c in kana)


def pronunciation(title, arguments):
    """Yield a reading, its Tokyo drops and the subset backed by named references."""
    kana_args = {}
    accents = defaultdict(dict)
    positional = 1
    invalid = False
    for arg in arguments.split("|") if arguments else ():
        if "=" in arg:
            key, value = (part.strip() for part in arg.split("=", 1))
        else:
            key, value = str(positional), arg.strip()
            positional += 1
        if key.isascii() and key.isdecimal():
            index = int(key)
            invalid |= index in kana_args
            kana_args[index] = reading(value.replace(".", ""))
        elif parameter := ACCENT_PARAM.fullmatch(key):
            index, field = int(parameter[1] or 1), parameter[2] or "drop"
            invalid |= field in accents[index]
            accents[index][field] = value
    if not kana_args:
        kana_args[1] = reading(title)
    terms = [kana for _, kana in sorted(kana_args.items())]
    found = {kana: (set(), set()) for kana in terms if mora_count(kana)}
    if invalid or sorted(kana_args) != list(range(1, len(terms) + 1)):
        return found
    drops = [index for index, fields in sorted(accents.items()) if "drop" in fields]
    if drops != list(range(1, len(drops) + 1)):
        return found
    for index, fields in sorted(accents.items()):
        kana = terms[min(index, len(terms)) - 1]
        if kana not in found or fields.get("_loc"):
            continue
        count = mora_count(kana)
        value = fields.get("drop", "")
        named = {"h": 0, "a": 1, "o": count}
        drop = int(value) if re.fullmatch(r"[0-9]{1,2}", value) else named.get(value)
        if fields.get("_note") or drop is None or not 0 <= drop <= count:
            found[kana][0].add(None)
            continue
        known, cited = found[kana]
        known.add(drop)
        if REFERENCES.intersection(ref.strip() for ref in fields.get("_ref", "").split(",")):
            cited.add(drop)
    return found


def page_patterns(title, wikitext):
    # Remove comments before reading references and ignore escaped template examples.
    wikitext = re.sub(r"<!--.*?-->|<nowiki\b[^>]*>.*?</nowiki>", "", wikitext, flags=re.DOTALL)
    headings = list(HEADING.finditer(wikitext))
    evidence = defaultdict(list)
    for i, heading in enumerate(headings):
        if heading[1].strip() not in JAPANESE:
            continue
        section = wikitext[heading.end():headings[i + 1].start() if i + 1 < len(headings) else None]
        calls = TEMPLATE.findall(section)
        if len(calls) != len(TEMPLATE_START.findall(section)):
            return {}
        for call in calls:
            for kana, (known, cited) in pronunciation(title, call).items():
                evidence[kana].append((known, cited))

    result = {}
    for kana, occurrences in evidence.items():
        known = occurrences[0][0]
        if not known or None in known or any(drops != known for drops, _ in occurrences):
            continue
        cited = set().union(*(refs for _, refs in occurrences))
        if cited == known:
            result[kana] = sorted(cited)
    return result


def course_pairs():
    return {
        (unicodedata.normalize("NFKC", spelling), reading(kana))
        for name in ("words.json", "extra_words.json")
        for _, spelling, kana, _ in json.loads((ROOT / "data" / name).read_text(encoding="utf-8"))
    }


def extract(dump, pairs):
    titles = {title for title, _ in pairs}
    rows = {}
    documents = ET.iterparse(dump, events=("start", "end"))
    _, root = next(documents)
    namespace = root.tag.removesuffix("mediawiki")
    for event, page in documents:
        if event != "end" or page.tag != namespace + "page":
            continue
        title = unicodedata.normalize("NFKC", page.findtext(namespace + "title", ""))
        if title in titles and page.findtext(namespace + "ns") == "0":
            for kana, drops in page_patterns(title, page.findtext(f"{namespace}revision/{namespace}text", "")).items():
                if (title, kana) in pairs:
                    rows.setdefault((title, kana), set()).add(tuple(drops))
        root.clear()
    return {pair: next(iter(choices)) for pair, choices in rows.items() if len(choices) == 1}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dump", type=Path, help="jawiktionary pages-articles.xml.bz2")
    parser.add_argument("output", type=Path, help="pitch.tsv destination")
    args = parser.parse_args()
    pairs = course_pairs()
    with bz2.open(args.dump, "rb") as dump:
        rows = extract(dump, pairs)
    if not rows:
        parser.error("dump returned no cited Japanese pitch accents for the course")
    data = "".join(f"{w}\t{k}\t{','.join(map(str, rows[w, k]))}\n" for w, k in sorted(rows)).encode("utf-8")
    args.output.write_bytes(data)
    many = sum(len(drops) > 1 for drops in rows.values())
    print(f"{len(rows)}/{len(pairs)} ({len(rows) / len(pairs):.2%}) matched, {many} with variants, {len(data)} bytes")


if __name__ == "__main__":
    main()
