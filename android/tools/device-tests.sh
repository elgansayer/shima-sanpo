#!/usr/bin/env bash
# Usage: device-tests.sh APKS OUT FONT_SCALE [am instrument options...]
# Use a disposable emulator. Set ANDROID_SERIAL if more than one device is connected.
set -euo pipefail
apks=${1:?APK directory required}
out=${2:?Output directory required}
font=${3:?Font scale required}
shift 3
app=com.elgansayer.shimasanpo
mkdir -p "$out"

adb install -r -g "$apks/app-debug.apk"
adb install -r "$apks/app-debug-androidTest.apk"
previous_font=$(adb shell settings get system font_scale | tr -d '\r')
previous_keyboard=$(adb shell settings get secure show_ime_with_hard_keyboard | tr -d '\r')
restore_setting() {
  local group=$1 key=$2 value=$3
  if [[ $value == null ]]; then
    adb shell settings delete "$group" "$key" >/dev/null || true
  else
    adb shell settings put "$group" "$key" "$value" >/dev/null || true
  fi
}
collect_device_results() {
  adb logcat -d > "$out/logcat.txt" || true
  adb exec-out screencap -p > "$out/device.png" || true
  restore_setting system font_scale "$previous_font"
  restore_setting secure show_ime_with_hard_keyboard "$previous_keyboard"
}
trap collect_device_results EXIT
adb shell settings put system font_scale "$font"
adb shell settings put secure show_ime_with_hard_keyboard 1
adb logcat -c

timeout --kill-after=15s 40m adb shell am instrument -w -r "$@" \
  "$app.test/com.elgansayer.shimasanpo.CourseTestRunner" |
  tee "$out/tests.txt" |
  awk '/^INSTRUMENTATION_STATUS: test=/ { t = substr($0, 30) }
       /^INSTRUMENTATION_STATUS_CODE: 1/ { print strftime("%H:%M:%S"), t; fflush() }
       /^INSTRUMENTATION_RESULT: stream=/ { result = 1 } result'

# ADB may exit zero even when JUnit failed. Require a successful run that executed tests.
if ! grep -Eq '^OK \([1-9][0-9]* tests?\)' "$out/tests.txt" ||
   ! grep -Eq '^INSTRUMENTATION_CODE: -1[[:space:]]*$' "$out/tests.txt"; then
  echo 'Instrumentation failed or ran zero tests.' >&2
  exit 1
fi
