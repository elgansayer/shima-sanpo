#!/usr/bin/env bash
# Installs a signed release APK on the connected emulator and opens every main screen (ui-walk.py).
#
# The instrumented tests need a debug build, so only this sees what the code shrinker took out.
# Usage: walk-release.sh APK OUT FONT_SCALE
set -uo pipefail
apk=$1 out=$2 font=$3
mkdir -p "$out"
adb install -r -g "$apk" || exit 1
adb shell settings put system font_scale "$font"
python3 "$(dirname "$0")/ui-walk.py" "$(adb get-serialno)" --shots "$out/shots" | tee "$out/walk.txt"
code=$?
adb logcat -d > "$out/logcat.txt"
adb shell settings put system font_scale 1.0
exit $code
