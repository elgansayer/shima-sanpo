#!/usr/bin/env bash
# Smoke-test the signed, minified APK on a fresh Google APIs emulator.
# Usage: walk-release.sh APK_DIR OUT FONT_SCALE
set -euo pipefail

apks=$1 out=$2 font=$3
app=com.elgansayer.shimasanpo
adb_cmd=${ADB:-adb}
walk="$(dirname "$0")/ui-walk.py"
mkdir -p "$out"

[[ $("$adb_cmd" shell getprop ro.kernel.qemu) == 1 ]]
serial=$("$adb_cmd" get-serialno)
export ANDROID_SERIAL=$serial
font_before=$("$adb_cmd" shell settings get system font_scale)
collect_results() {
  "$adb_cmd" logcat -d > "$out/logcat.txt" || true
  if [[ $font_before == null ]]; then
    "$adb_cmd" shell settings delete system font_scale || true
  else
    "$adb_cmd" shell settings put system font_scale "$font_before" || true
  fi
}
trap collect_results EXIT

"$adb_cmd" install -g "$apks/walk-release.apk"
"$adb_cmd" shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
"$adb_cmd" shell wm dismiss-keyguard >/dev/null 2>&1 || true
"$adb_cmd" shell settings put system font_scale "$font"
timeout --kill-after=15s 5m python3 "$walk" "$serial" --library-only --shots "$out/shots" | tee "$out/library.txt"

# Reproduce an installed course with the current database generated for instrumentation.
fixture=$(mktemp -d)
trap 'collect_results; rm -rf -- "$fixture"' EXIT
unzip -j "$apks/app-debug-androidTest.apk" assets/content/content.db assets/content/content.sha256 -d "$fixture"
"$adb_cmd" root
"$adb_cmd" wait-for-device
"$adb_cmd" shell am force-stop "$app"
app_data="/data/user/0/$app"
content="$app_data/no_backup/content"
owner=$("$adb_cmd" shell stat -c '%u:%g' "$app_data")
[[ $owner =~ ^[0-9]+:[0-9]+$ ]]
"$adb_cmd" shell mkdir -p "$content"
for file in content.db content.sha256; do
  "$adb_cmd" push "$fixture/$file" "$content/$file"
done
"$adb_cmd" shell chown -R "$owner" "$content"
"$adb_cmd" shell restorecon -R "$content"

timeout --kill-after=15s 10m python3 "$walk" "$serial" --shots "$out/shots" | tee "$out/walk.txt"
