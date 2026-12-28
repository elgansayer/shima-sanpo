#!/usr/bin/env bash
# Runs the instrumented tests of built debug APKs on the connected device or emulator.
#
# Usage: device-tests.sh APKS OUT FONT_SCALE [am instrument options...]
#   APKS        directory that holds app-debug.apk and app-debug-androidTest.apk
#   OUT         directory for the test output, the log and the pictures of the screens
#   FONT_SCALE  Android's own text size during the run (1.0 is the default, 2.0 the largest)
# Example: device-tests.sh apks out 2.0 -e shots true -e class com.elgansayer.shimasanpo.KeyboardTest
#
# It installs over an existing debug build and the tests replace that app's data, so give it a
# device of its own. Set ANDROID_SERIAL when more than one is connected.
set -uo pipefail
apks=$1 out=$2 font=$3
shift 3
app=com.elgansayer.shimasanpo
mkdir -p "$out"

adb install -r -g "$(find "$apks" -name app-debug.apk | head -1)" || exit 1
adb install -r "$(find "$apks" -name app-debug-androidTest.apk | head -1)" || exit 1
adb shell settings put system font_scale "$font"
adb shell settings put secure show_ime_with_hard_keyboard 1
adb logcat -c

# Shows each test as it starts, so that one that hangs has a name; tests.txt gets everything.
timeout 45m adb shell am instrument -w -r "$@" "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/tests.txt" |
  awk '/^INSTRUMENTATION_STATUS: test=/ { t = substr($0, 30) }
       /^INSTRUMENTATION_STATUS_CODE: 1/ { print strftime("%H:%M:%S"), t; fflush() }
       /^INSTRUMENTATION_RESULT: stream=/ { on = 1 } on'
adb logcat -d > "$out/logcat.txt"
adb exec-out run-as "$app" tar -c files/shots 2>/dev/null | tar -x -C "$out" 2>/dev/null
adb shell settings put system font_scale 1.0

# "am instrument" ends with 0 whatever the tests did; only its last lines say how they went.
grep -Eq '^OK \([1-9][0-9]* tests?\)' "$out/tests.txt"
