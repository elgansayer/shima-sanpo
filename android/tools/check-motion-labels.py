#!/usr/bin/env python3
"""Check the Android Reduce motion label against the Shima web source catalogue."""
from pathlib import Path
from xml.etree import ElementTree

root = Path(__file__).resolve().parents[2]
catalogue = root / "web/locales/interface.txt"
rows = [
    row.split("|")
    for row in catalogue.read_text(encoding="utf-8").splitlines()
    if row and not row.startswith("#")
]
field = rows[0].index("reduceMotion")
resource_root = root / "android/app/src/main/res"
for row in rows[1:]:
    tag = row[0]
    qualifier = {"en": "values", "id": "values-in"}.get(tag, f"values-{tag}")
    file = resource_root / qualifier / "shell.xml"
    label = ElementTree.parse(file).findtext("string[@name='lib_reduce_motion']")
    if label != row[field]:
        raise SystemExit(f"Motion label differs from the web catalogue in {file}")
print(f"{len(rows) - 1} motion labels match the web catalogue.")
