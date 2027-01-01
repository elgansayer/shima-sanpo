"""Capture the debug gallery on a disposable Android emulator."""

import argparse
import io
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageChops


APP = "com.elgansayer.shimasanpo"
ACTIVITY = f"{APP}/.ui.gallery.UiGalleryActivity"
SYSTEM_IMAGE = "google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.043/12960925:userdebug/dev-keys"
HIERARCHY = "/data/local/tmp/renshuu-gallery.xml"
PRIMARY_ACTION = "Open the Japanese conversation"
BOUNDS = r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]"


class Unavailable(RuntimeError):
    """The pinned runtime could not be used."""


class GalleryDevice:
    def __init__(self, adb, serial):
        if not re.fullmatch(r"emulator-\d+", serial or ""):
            raise Unavailable("set ANDROID_SERIAL to your disposable emulator's serial")
        if not shutil.which(adb):
            raise Unavailable(f"ADB was not found at {adb}")
        self.command = [adb, "-s", serial]

    def adb(self, *args):
        return subprocess.run([*self.command, *args], check=True, stdout=subprocess.PIPE, timeout=120).stdout

    def shell(self, *args):
        return self.adb("shell", *args).decode().strip()

    def check_runtime(self):
        try:
            boot = self.shell("getprop", "sys.boot_completed")
            fingerprint = self.shell("getprop", "ro.system.build.fingerprint")
            locale = self.shell("getprop", "persist.sys.locale") or self.shell("getprop", "ro.product.locale")
            qemu = self.shell("getprop", "ro.boot.qemu") or self.shell("getprop", "ro.kernel.qemu")
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
            raise Unavailable("the selected emulator did not respond to ADB") from error
        if boot != "1" or qemu != "1" or fingerprint != SYSTEM_IMAGE or locale != "en-US":
            raise Unavailable(f"expected a booted en-US emulator with {SYSTEM_IMAGE}; got {fingerprint} ({locale})")
        return f"{fingerprint}\nLocale {locale}\n"

    def install(self, apk):
        if not apk.is_file():
            raise RuntimeError(f"debug APK missing at {apk}")
        self.adb("install", "-r", "-g", str(apk))
        for name in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
            self.shell("settings", "put", "global", name, "0")
        self.shell("wm", "fixed-to-user-rotation", "enabled")
        self.shell("wm", "user-rotation", "lock", "0")
        self.shell("wm", "density", "440")
        self.shell("wm", "dismiss-keyguard")
        nav = self.shell("settings", "get", "secure", "navigation_mode")
        if nav != "2":
            self.shell("cmd", "overlay", "enable-exclusive", "--category", "com.android.internal.systemui.navbar.gestural")

    def launch(self, width, height, font_scale):
        self.shell("am", "force-stop", APP)
        self.shell("wm", "size", f"{width}x{height}")
        self.shell("settings", "put", "system", "font_scale", font_scale)
        result = self.shell("am", "start", "-W", "-n", ACTIVITY)
        if "Status: ok" not in result:
            raise RuntimeError(f"could not start debug gallery\n{result}")
        self.node("Renshuu UI gallery")

    def nodes(self):
        self.shell("rm", "-f", HIERARCHY)
        self.shell("uiautomator", "dump", HIERARCHY)
        root = ET.fromstring(self.adb("exec-out", "cat", HIERARCHY))
        return [node for node in root.iter("node") if node.get("package") == APP]

    def node(self, text, **attributes):
        for node in self.nodes():
            if node.get("text") == text and all(node.get(key) == value for key, value in attributes.items()):
                return node
        raise RuntimeError(f"gallery control {text!r} with attributes {attributes} was not visible")

    def tap(self, text):
        node = self.node(text, clickable="true")
        match = re.fullmatch(BOUNDS, node.get("bounds", ""))
        if not match:
            raise RuntimeError(f"could not read bounds of {text!r}")
        left, top, right, bottom = map(int, match.groups())
        self.shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))

    def check_choice(self, text):
        node = self.node(text, clickable="true")
        if node.get("checked") != "true" and node.get("selected") != "true":
            raise RuntimeError(f"gallery choice {text!r} did not become selected")

    def capture_focus(self, out, width, height):
        trace = out.with_suffix(".focus.txt")
        with trace.open("w", encoding="utf-8") as log:
            for step in range(1, 6):
                self.shell("input", "keyboard", "keyevent", "KEYCODE_TAB")
                focused = [node for node in self.nodes() if node.get("focused") == "true"]
                labels = [" ".join(item.get("text", "") for item in node.iter("node")).strip() for node in focused]
                print(f"Tab {step}: {labels}", file=log)
                if any(PRIMARY_ACTION in label for label in labels):
                    break
            log.write(self.adb("exec-out", "cat", HIERARCHY).decode() + "\n")
        # Some Compose nodes omit input focus in Android's accessibility dump. The primary
        # action follows four fixture choices. Capture keyboard focus before checking Enter.
        self.capture(out, width, height)
        self.shell("input", "keyboard", "keyevent", "KEYCODE_ENTER")
        self.node("Actions used: 1")

    def content_bounds(self, width, height):
        windows = self.shell("dumpsys", "window", "displays")

        def bar_bounds(name):
            pattern = rf"\b(?:mType|type)={name}\b[^\n]*?\b(?:mFrame|frame)={BOUNDS}"
            frames = {tuple(map(int, match)) for match in re.findall(pattern, windows)}
            if len(frames) != 1:
                raise RuntimeError(f"could not find an unambiguous system {name} frame: {sorted(frames)}")
            return frames.pop()

        status, navigation = bar_bounds("statusBars"), bar_bounds("navigationBars")
        if (status[:3] != (0, 0, width) or navigation[::2] != (0, width) or navigation[3] != height
                or not 0 < status[3] < navigation[1] < height):
            raise RuntimeError(f"unexpected system bars at {status} and {navigation} for {width}x{height}")
        return (0, status[3], width, navigation[1])

    def capture(self, out, width, height):
        clip = self.content_bounds(width, height)
        previous = None
        matches = 0
        for _ in range(12):
            with Image.open(io.BytesIO(self.adb("exec-out", "screencap", "-p"))) as raw:
                if raw.size != (width, height):
                    raise RuntimeError(f"expected {width}x{height}, got {raw.size} in screencap")
                frame = raw.crop(clip).convert("RGB")
            matches = matches + 1 if previous and ImageChops.difference(previous, frame).getbbox() is None else 0
            if matches == 2:
                frame.save(out)
                print(f"Captured {out.name} {frame.width}x{frame.height} (screen crop {clip})", flush=True)
                return
            previous = frame
            time.sleep(0.25)
        raise RuntimeError(f"gallery never settled for {out.name}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--serial", default=os.environ.get("ANDROID_SERIAL"))
    parser.add_argument("--adb", default=os.environ.get("ADB", "adb"))
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    try:
        device = GalleryDevice(args.adb, args.serial)
        (args.out / "runtime.txt").write_text(device.check_runtime(), encoding="utf-8")
        device.install(args.apk)

        device.launch(1080, 2280, "1.0")
        device.check_choice("Light")
        device.check_choice("100%")
        device.capture_focus(args.out / "light.png", 1080, 2280)

        device.launch(880, 1980, "2.0")
        device.tap("White on black")
        device.tap("150%")
        device.check_choice("White on black")
        device.check_choice("150%")
        device.capture_focus(args.out / "black-large.png", 880, 1980)
        for _ in range(3):
            device.shell("input", "swipe", "440", "1750", "440", "500", "400")
        device.node("Personal island · 朝の会話")
        device.node("My islands", clickable="true")
        device.capture(args.out / "black-large-tags.png", 880, 1980)
    except Unavailable as error:
        message = f"Android visual runtime unavailable: {error}"
        (args.out / "runtime.txt").write_text(message + "\n", encoding="utf-8")
        print(message, file=sys.stderr)
        return 2
    except (RuntimeError, OSError, ET.ParseError, subprocess.SubprocessError) as error:
        print(f"Android capture failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
