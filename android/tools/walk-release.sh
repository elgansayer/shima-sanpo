#!/usr/bin/env bash
# Usage: walk-release.sh SIGNED_APK OUT FONT_SCALE
# Run on a fresh emulator. This checks the minified APK without publishing it.
set -euo pipefail
apk=${1:?Signed release APK required}
out=${2:?Output directory required}
font=${3:?Font scale required}
mkdir -p "$out"
serial=$(adb get-serialno)
adb install -r -g "$apk"
previous_font=$(adb shell settings get system font_scale | tr -d '\r')
collect_release_results() {
  adb logcat -d > "$out/logcat.txt" || true
  if [[ $previous_font == null ]]; then
    adb shell settings delete system font_scale >/dev/null || true
  else
    adb shell settings put system font_scale "$previous_font" >/dev/null || true
  fi
}
trap collect_release_results EXIT
adb shell settings put system font_scale "$font"
timeout --kill-after=15s 5m python3 "$(dirname "$0")/ui-walk.py" "$serial" --library --shots "$out/shots" |
  tee "$out/walk.txt"
