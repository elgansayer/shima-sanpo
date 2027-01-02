"""Regenerate Android shell strings from the shared menu and Android settings tables."""
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "android"
SHARED = {
    "islands": "islands", "study": "study", "settings": "settings",
    "language": "languageSettings", "reading_appearance": "readingAppearance",
    "playback_voices": "playbackVoices", "practice": "practice",
    "offline_downloads": "downloads", "your_data": "yourData",
    "due_review": "dueReview", "continue_lesson": "continueLesson",
}

SHARED_DISPLAY_AND_IMPORT = {
    "reduce_motion": "reduceMotion", "imported_library": "importedLibrary",
    "import_duplicate": "packAlreadyImported", "open_imported_island": "openLesson",
}


def table(path):
    headers, *rows = [line.split("|") for line in path.read_text().splitlines()]
    assert len(rows) == len({row[0] for row in rows}) == 25
    assert all(len(row) == len(headers) and all(row) for row in rows)
    return {row[0]: dict(zip(headers[1:], row[1:])) for row in rows}


def generate():
    shared = table(ROOT / "web/locales/interface.txt")
    android = table(ANDROID / "locales/shell.txt")
    assert shared.keys() == android.keys()
    for tag, local in android.items():
        strs = {name: shared[tag][key] for name, key in SHARED.items()}
        strs["lesson_position"] = shared[tag]["line"] + " %1$d / %2$d"
        strs.update(local)
        strs.update({name: shared[tag][key] for name, key in SHARED_DISPLAY_AND_IMPORT.items()})
        qualifier = "" if tag == "en" else "-" + ("in" if tag == "id" else tag)
        target = ANDROID / f"app/src/main/res/values{qualifier}/shell.xml"
        rows = [f'    <string name="lib_{name}">{escape(text.replace(chr(39), chr(92) + chr(39)))}</string>'
                for name, text in strs.items()]
        target.write_text("<resources>\n" + "\n".join(rows) + "\n</resources>\n")


if __name__ == "__main__":
    generate()
