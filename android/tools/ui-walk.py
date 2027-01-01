#!/usr/bin/env python3
"""Tap through every main screen of an installed build with adb + uiautomator and report crashes.

Used to smoke-test the minified release build, which the instrumented tests (debug only) do not
cover. Usage: tools/ui-walk.py SERIAL [--library] [--shots DIR]

Use --library for a fresh install without a downloaded Japanese course.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = os.environ.get("ADB", "adb")
PKG = "com.elgansayer.shimasanpo"
serial = sys.argv[1]
shots = sys.argv[sys.argv.index("--shots") + 1] if "--shots" in sys.argv else None


def adb(*args, check=False):
    return subprocess.run([ADB, "-s", serial, *args], capture_output=True, text=True, errors="replace", check=check).stdout


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ri-walk.xml")
    raw = adb("exec-out", "cat", "/sdcard/ri-walk.xml")
    try:
        return list(ET.fromstring(raw[raw.index("<?xml"):] if "<?xml" in raw else raw).iter("node"))
    except Exception:
        return []


def find(label):
    """Centre of the matching node; for navigation tabs the bottom-most match wins."""
    hits = []
    for n in nodes():
        if label in (n.get("text"), n.get("content-desc")):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
    if not hits:
        return None
    return max(hits, key=lambda p: p[1]) if label in ("Islands", "Study", "Review", "Progress", "Settings") else hits[0]


def tap(label, scrolls=6):
    for _ in range(scrolls + 1):
        p = find(label)
        if p:
            adb("shell", "input", "tap", str(p[0]), str(p[1]))
            time.sleep(2.5)
            return True
        adb("shell", "input", "swipe", "500", "1500", "500", "700", "300")
        time.sleep(0.8)
    return False


def alive():
    return adb("shell", "pidof", PKG).strip() != ""


def wait_for(label, seconds=20):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline and alive():
        if find(label):
            return True
        time.sleep(0.5)
    return False


def shot(name):
    if shots:
        os.makedirs(shots, exist_ok=True)
        adb("shell", "screencap", "-p", "/sdcard/ri-shot.png")
        subprocess.run([ADB, "-s", serial, "pull", "/sdcard/ri-shot.png", os.path.join(shots, name + ".png")], capture_output=True)


def library_smoke():
    opened = wait_for("Shima Sanpo")
    shot("01-library")
    created = opened and tap("Create")
    if created and wait_for("Language name or code"):
        created = tap("Language name or code", scrolls=0)
        if created:
            adb("shell", "input", "text", "ja", check=True)
            created = wait_for("Japanese") and tap("Japanese", scrolls=0)
    editor = created and wait_for("Save")
    shot("02-create")
    crashes = adb("logcat", "-b", "crash", "-d")
    crashed = bool(re.search(r"Process: " + re.escape(PKG) + r"[:,]", crashes))
    results = [("open library", opened), ("open Create editor", editor), ("process alive without a crash", alive() and not crashed)]
    for label, ok in results:
        print(("PASS " if ok else "FAIL ") + label)
    return 0 if all(ok for _, ok in results) else 1


adb("logcat", "-c")
adb("shell", "am", "force-stop", PKG)
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
time.sleep(5)
if "--library" in sys.argv:
    sys.exit(library_smoke())
results = []
if find("Welcome to Shima Sanpo"):
    shot("00-voices")
    tap("Start learning") or tap("Continue without both voices")
results.append(("islands", bool(find("Your islands")) and alive()))
shot("01-islands")
for tab in ["Study", "Review", "Progress", "Settings"]:
    ok = tap(tab) and alive()
    results.append((tab, ok))
    shot("02-" + tab.lower())
# Every link of the Study and Settings tabs. Settings titles repeat words of their own links, so each
# tab is known by a label only its first screen has.
LINKS = {
    "Study": ("Listen and speak", [
        "Course journey", "Vocabulary", "Kanji journey", "Exam centre", "Translate and talk", "Native listening",
        "Coach (optional AI)", "Lab (optional AI)", "New personal island"]),
    "Settings": ("Repeats, pauses, answer time and route", [
        "Text and size", "Japanese", "Colours", "Practice and reminders", "Playback routine", "AI and translation",
        "Speed and playback", "Offline voices", "Online voices (optional)", "Offline downloads", "Backup & restore", "About"]),
}


def open_tab(tab, mark):
    """Tap the tab until its first screen is really showing (a tap during a transition can be lost)."""
    for _ in range(4):
        tap(tab, scrolls=0)
        for _ in range(3):
            if find(mark):
                return True
            adb("shell", "input", "swipe", "500", "700", "500", "1500", "300")
            time.sleep(0.5)
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)
        if not find("Study"):
            # Back left the app: reopen it where it was.
            adb("shell", "am", "start", "-n", f"{PKG}/.MainActivity")
            time.sleep(3)
    return False


for tab, (mark, links) in LINKS.items():
    for link in links:
        ok = open_tab(tab, mark) and tap(link)
        time.sleep(1)
        # The link has gone somewhere: either its subtitle's screen or at least not the tab's first screen.
        ok = ok and alive() and not find(mark)
        results.append((f"{tab} > {link}", ok))
        shot("03-" + re.sub(r"[^a-z]+", "-", f"{tab} {link}".lower()).strip("-"))
tap("Islands")
tap("N5")
time.sleep(1)
crash = [l for l in adb("logcat", "-d").splitlines() if "FATAL EXCEPTION" in l or ("AndroidRuntime" in l and " E " in l)]
for name, ok in results:
    print(("PASS " if ok else "FAIL ") + name)
print("crash lines:", len(crash))
for l in crash[:10]:
    print(l)
sys.exit(0 if all(ok for _, ok in results) and not crash else 1)
