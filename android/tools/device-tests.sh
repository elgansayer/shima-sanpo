#!/usr/bin/env bash
# Run the debug APK tests on a dedicated emulator.
# Usage: device-tests.sh APK_DIR OUT FONT_SCALE [am instrument options...]
set -euo pipefail

apks=$1 out=$2 font=$3
shift 3
app=com.elgansayer.shimasanpo
adb_cmd=${ADB:-adb}
mkdir -p "$out"

font_before=$("$adb_cmd" shell settings get system font_scale)
ime_before=$("$adb_cmd" shell settings get secure show_ime_with_hard_keyboard)
collect_results() {
  "$adb_cmd" logcat -d > "$out/logcat.txt" || true
  "$adb_cmd" exec-out screencap -p > "$out/device.png" || true
  if [[ $font_before == null ]]; then
    "$adb_cmd" shell settings delete system font_scale || true
  else
    "$adb_cmd" shell settings put system font_scale "$font_before" || true
  fi
  if [[ $ime_before == null ]]; then
    "$adb_cmd" shell settings delete secure show_ime_with_hard_keyboard || true
  else
    "$adb_cmd" shell settings put secure show_ime_with_hard_keyboard "$ime_before" || true
  fi
}
trap collect_results EXIT

"$adb_cmd" install -r -g "$apks/app-debug.apk"
"$adb_cmd" install -r "$apks/app-debug-androidTest.apk"
"$adb_cmd" shell settings put system font_scale "$font"
"$adb_cmd" shell settings put secure show_ime_with_hard_keyboard 1
"$adb_cmd" shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
"$adb_cmd" shell wm dismiss-keyguard >/dev/null 2>&1 || true
# Android 15 pre-starts the default IME at boot, which then ignores show_ime_with_hard_keyboard
# being set afterwards. Restart it there so the keyboard opens when a test focuses a field.
sdk=$("$adb_cmd" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r' || true)
ime=$("$adb_cmd" shell ime list -s 2>/dev/null | head -n1 | tr -d '\r' || true)
if [[ ${sdk:-0} -eq 35 && -n $ime ]]; then
  "$adb_cmd" shell am force-stop "${ime%%/*}" >/dev/null 2>&1 || true
fi
# Some API 26 emulators refuse to clear logd over adb (exit 1); stale logcat is harmless.
"$adb_cmd" logcat -c >/dev/null 2>&1 || "$adb_cmd" shell logcat -b all -c >/dev/null 2>&1 || true

# Record raw output and surface the running test in CI, including when a shard times out.
timeout --kill-after=15s 45m "$adb_cmd" shell am instrument -w -r "$@" "$app.test/$app.CourseTestRunner" 2>&1 |
  tee "$out/tests.txt" |
  awk '/^INSTRUMENTATION_STATUS: test=/ { test = substr($0, index($0, "test=") + 5) }
       /^INSTRUMENTATION_STATUS_CODE: 1[[:space:]]*$/ { print strftime("%H:%M:%S"), test; fflush() }
       /^INSTRUMENTATION_RESULT: stream=/ { summary = 1 } summary'

# am instrument can return zero on an assertion failure or an empty test selection.
if ! grep -Eq '^OK \([1-9][0-9]* tests?\)[[:space:]]*$' "$out/tests.txt" ||
   ! grep -Eq '^INSTRUMENTATION_CODE: -1[[:space:]]*$' "$out/tests.txt"; then
  echo "Instrumentation did not report a passing, nonempty test run. See $out/tests.txt." >&2
  exit 1
fi
