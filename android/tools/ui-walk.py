#!/usr/bin/env python3
"""Tap through every main screen of an installed build with adb + uiautomator and report crashes.

Used to smoke-test the minified release build, which the instrumented tests (debug only) do not
cover. Use --library-only to check the landing screen of a clean installation.
"""
import argparse
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = os.environ.get("ADB", "adb")
PKG = "com.elgansayer.shimasanpo"
options = argparse.ArgumentParser(description=__doc__)
options.add_argument("serial")
options.add_argument("--shots")
options.add_argument("--library-only", action="store_true")
args = options.parse_args()
TABS = ("Islands", "Create", "Study", "Review", "Progress", "Settings")


def adb(*command, check=False):
    return subprocess.run([ADB, "-s", args.serial, *command], capture_output=True, text=True, errors="replace", check=check).stdout


def nodes():
    raw = adb("shell", "rm -f /sdcard/ri-walk.xml; uiautomator dump /sdcard/ri-walk.xml && cat /sdcard/ri-walk.xml")
    try:
        return list(ET.fromstring(raw[raw.index("<?xml"):] if "<?xml" in raw else raw).iter("node"))
    except ET.ParseError:
        return []


def find(label, snapshot=None, *, button_title=False):
    """Centre of the matching node; for navigation tabs the bottom-most match wins."""
    hits = []
    for n in nodes() if snapshot is None else snapshot:
        if button_title:
            if n.get("clickable") != "true":
                continue
            # Settings rows expose their title before the secondary text.
            title = next((child.get("text") for child in n.iter("node") if child.get("text")), None)
            if title != label:
                continue
        elif label not in (n.get("text"), n.get("content-desc")):
            continue
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
    if not hits:
        return None
    return max(hits, key=lambda p: p[1]) if label in TABS else hits[0]


def swipe(up):
    start, end = (3, 2) if up else (2, 3)
    adb("shell", "input", "swipe", str(width // 2), str(height * start // 4),
        str(width // 2), str(height * end // 4), "300")
    time.sleep(0.5)


def reveal(label, scrolls=8, *, button_title=False):
    for attempt in range(scrolls + 1):
        p = find(label, button_title=button_title)
        if p:
            return p
        if attempt < scrolls:
            swipe(up=True)
    return None


def tap(label, scrolls=8, *, button_title=False):
    p = reveal(label, scrolls, button_title=button_title)
    if p is None:
        return False
    adb("shell", "input", "tap", str(p[0]), str(p[1]), check=True)
    time.sleep(1)
    return True


def alive():
    return adb("shell", "pidof", PKG).strip() != ""


def shot(name):
    if args.shots:
        os.makedirs(args.shots, exist_ok=True)
        adb("shell", "screencap", "-p", "/sdcard/ri-shot.png")
        adb("pull", "/sdcard/ri-shot.png", os.path.join(args.shots, name + ".png"))


def wait_for(*labels, seconds=20):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline and alive():
        snapshot = nodes()
        # The emulator launcher can show its own ANR over an otherwise working app.
        if find("Pixel Launcher isn't responding", snapshot):
            close_launcher = find("Close app", snapshot)
            if close_launcher:
                adb("shell", "input", "tap", str(close_launcher[0]), str(close_launcher[1]), check=True)
                time.sleep(1)
                continue
        for label in labels:
            if find(label, snapshot):
                return label
        time.sleep(0.5)
    return None


def open_tab(tab, mark, editor=False):
    """Reselecting a tab returns to its first screen if a child screen was saved."""
    for _ in range(2):
        if tap(tab, scrolls=0):
            for _ in range(4):
                snapshot = nodes()
                if find(mark, snapshot) and (editor or not find("Back", snapshot)):
                    return alive()
                swipe(up=False)
    return False


def check(name, ok):
    print(("PASS " if ok else "FAIL ") + name, flush=True)
    shot(re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-"))
    return ok


def walk_library():
    if not check("Choose a language", wait_for("Choose a language")):
        return False
    if not check("Select Japanese", tap("Japanese") and tap("Continue")):
        return False
    if not check("Display setup", wait_for("Set up your display") and tap("Skip display setup")):
        return False
    return check("Library landing", wait_for("Islands") and reveal("Find courses"))


def walk_course():
    ready = wait_for("Welcome to Shima Sanpo", "Your islands", seconds=45)
    if ready == "Welcome to Shima Sanpo" and not check("Voice check", tap("Start learning")):
        return False
    if not check("Islands", ready and wait_for("Your islands")):
        return False

    results = [
        check("Island lesson", tap("Island 1") and wait_for("Island options")),
        check("Create", open_tab("Create", "Save", editor=True)),
        check("Review", open_tab("Review", "No reviews due")),
        check("Progress", open_tab("Progress", "Today")),
    ]
    # Match each destination's header and its Back control so that a link still
    # visible on the tab cannot be mistaken for an opened screen.
    links = {
        "Study": ("Listen and speak", [
            ("Course journey", "Course journey"), ("Vocabulary", "Vocabulary"),
            ("Kanji journey", "Kanji journey"), ("Exam centre", "Exam centre"),
            ("Translate and talk", "Translate and talk"), ("Native listening", "Native listening"),
            ("Coach (optional AI)", "Kana coach"), ("Lab (optional AI)", "Lab"),
            ("New personal island", "New personal island"),
        ]),
        "Settings": ("Reading and appearance", [
            ("Text and size", "Text and size"), ("Japanese", "Japanese"), ("Colours", "Colours"),
            ("Practice and reminders", "Practice and reminders"), ("Playback routine", "Playback routine"),
            ("AI and translation", "AI and translation"), ("Speed and playback", "Speed and playback"),
            ("Offline voices", "Offline voices"), ("Online voices (optional)", "Online voices"),
            ("Offline downloads", "Offline downloads"), ("Backup & restore", "Backup & restore"),
            ("About", "About"),
        ]),
    }
    for tab, (marker, destinations) in links.items():
        for link, title in destinations:
            # The course keeps its last view, so its back control may say "Island map".
            back = {
                "New personal island": ("Close island builder",),
                "Course journey": ("Back", "Island map"),
            }.get(link, ("Back",))
            ok = (
                open_tab(tab, marker) and tap(link, button_title=tab == "Settings")
                and wait_for(title) and wait_for(*back)
            )
            results.append(check(f"{tab} > {link}", ok))
    return all(results)


width, height = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size", check=True))[-1])
adb("logcat", "-c")
adb("shell", "am", "force-stop", PKG, check=True)
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity", check=True)
if args.library_only:
    passed = walk_library()
else:
    passed = walk_course()
crash = [line for line in adb("logcat", "-d", "-b", "crash", check=True).splitlines() if "FATAL EXCEPTION" in line]
for line in crash:
    print(line)
sys.exit(0 if passed and not crash else 1)
