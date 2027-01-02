#!/usr/bin/env python3
"""Check selected Android labels against the Shima web source catalogue."""
from pathlib import Path
from xml.etree import ElementTree

root = Path(__file__).resolve().parents[2]
catalogue = root / "web/locales/interface.txt"
rows = [
    row.split("|")
    for row in catalogue.read_text(encoding="utf-8").splitlines()
    if row and not row.startswith("#")
]
fields = {
    "lib_reduce_motion": rows[0].index("reduceMotion"),
    "lib_imported_library": rows[0].index("importedLibrary"),
    "lib_import_duplicate": rows[0].index("packAlreadyImported"),
    "lib_open_imported_island": rows[0].index("openLesson"),
}
resource_root = root / "android/app/src/main/res"
for row in rows[1:]:
    tag = row[0]
    qualifier = {"en": "values", "id": "values-in"}.get(tag, f"values-{tag}")
    file = resource_root / qualifier / "shell.xml"
    resources = ElementTree.parse(file)
    for name, field in fields.items():
        label = resources.findtext(f"string[@name='{name}']")
        if label is None or label.replace("\\'", "'") != row[field]:
            raise SystemExit(f"{name} differs from the web catalogue in {file}")
print(f"{len(fields)} shared labels match the web catalogue across {len(rows) - 1} locales.")
