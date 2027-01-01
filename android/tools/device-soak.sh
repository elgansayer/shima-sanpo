#!/usr/bin/env bash
# Screen-off playback soak test for Shima Sanpo on an emulator or a physical device.
#
#   tools/device-soak.sh [-s SERIAL] [-m MINUTES] [--apk PATH] [--offline] [--doze] [--out DIR]
#
# What it does, using only adb and the app's real UI:
#   1. optionally installs the APK, grants the notification permission (Android 13+);
#   2. optionally requests Wi-Fi and mobile data off and checks for a default network (--offline);
#   3. opens the player, taps Play (finishing onboarding first on a clean install);
#   4. turns the display off with KEYCODE_SLEEP (no screen-wake trick is involved);
#   5. optionally forces Doze (--doze: battery unplugged + deviceidle force-idle);
#   6. every 5 minutes records media_session state + metadata, the foreground service and
#      wake locks, so the log shows the line/island advancing with the screen off;
#   7. after MINUTES wakes the screen, captures dumpsys media_session/audio/power and a
#      screenshot, pauses playback and restores the device settings it changed.
#
# Pass criteria (checked at the end and printed as PASS/FAIL lines):
#   - the session reports state=PLAYING (3) at every sample;
#   - with --offline, Android reports no default network at the start and every sample;
#   - the displayed sentence or line number in the metadata changed during the run;
#   - the app's foreground service is still running at the end.
#
# Requirements: adb on PATH (or ADB=/path/to/adb), python3 on the host.
set -euo pipefail

PKG=com.elgansayer.shimasanpo
ADB=${ADB:-adb}
SERIAL=""
MINUTES=60
APK=""
OFFLINE=0
DOZE=0
OUT=""

while [ $# -gt 0 ]; do
  case "$1" in
    -s) SERIAL=$2; shift 2 ;;
    -m) MINUTES=$2; shift 2 ;;
    --apk) APK=$2; shift 2 ;;
    --offline) OFFLINE=1; shift ;;
    --doze) DOZE=1; shift ;;
    --out) OUT=$2; shift 2 ;;
    -h|--help) sed -n '2,26p' "$0"; exit 0 ;;
    *) echo "unknown argument: $1" >&2; exit 2 ;;
  esac
done

a() { if [ -n "$SERIAL" ]; then "$ADB" -s "$SERIAL" "$@"; else "$ADB" "$@"; fi; }
sh_() { a shell "$@" </dev/null; }
stamp() { date -u +%Y-%m-%dT%H:%M:%SZ; }

[ -n "$OUT" ] || OUT="soak-$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$OUT"
LOG="$OUT/soak.log"
log() { echo "[$(stamp)] $*" | tee -a "$LOG"; }

log "device: $(sh_ getprop ro.product.model) / Android $(sh_ getprop ro.build.version.release) (SDK $(sh_ getprop ro.build.version.sdk))"
SDK=$(sh_ getprop ro.build.version.sdk | tr -d '\r')

if [ -n "$APK" ]; then log "installing $APK"; a install -r "$APK" >>"$LOG" 2>&1; fi
sh_ pm path "$PKG" >/dev/null || { log "FAIL app $PKG is not installed"; exit 1; }
log "app version: $(sh_ dumpsys package "$PKG" | grep -m1 versionName | tr -d ' \r')"
[ "$SDK" -ge 33 ] && sh_ pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true

WIFI_CHANGED=0
DATA_CHANGED=0
DOZE_REQUESTED=0
restore() {
  log "restoring device settings"
  if [ "$DOZE_REQUESTED" = 1 ]; then sh_ dumpsys deviceidle unforce >/dev/null 2>&1 || true; sh_ dumpsys battery reset >/dev/null 2>&1 || true; fi
  if [ "$WIFI_CHANGED" = 1 ]; then sh_ svc wifi enable >/dev/null 2>&1 || log "Check the Wi-Fi setting manually"; fi
  if [ "$DATA_CHANGED" = 1 ]; then sh_ svc data enable >/dev/null 2>&1 || log "Check the mobile data setting manually"; fi
}
trap restore EXIT

# Android 8 can reject a shell request to change Wi-Fi. The command alone is not
# evidence that playback worked offline. An unrecognised dump is inconclusive too.
default_network() {
  sh_ dumpsys connectivity | tr -d '\r' | sed -n 's/^[[:space:]]*Active default network:[[:space:]]*//p'
}
if [ "$OFFLINE" = 1 ]; then
  log "requesting Wi-Fi and mobile data off"
  if [ "$(sh_ settings get global wifi_on | tr -d '\r')" = 1 ] && sh_ svc wifi disable; then WIFI_CHANGED=1; fi
  if [ "$(sh_ settings get global mobile_data | tr -d '\r')" = 1 ] && sh_ svc data disable; then DATA_CHANGED=1; fi
  for _ in {1..10}; do
    NETWORK=$(default_network)
    if [ "$NETWORK" = none ]; then break; fi
    sleep 1
  done
  log "default network before playback: ${NETWORK:-unknown}"
  if [ "$NETWORK" != none ]; then
    log "FAIL cannot verify offline playback. Disconnect the test device in Settings and retry."
    exit 1
  fi
fi

# Tap the first node whose content-desc or text equals one of the given labels.
tap() {
  sh_ uiautomator dump /sdcard/ri-ui.xml >/dev/null 2>&1 || return 1
  a pull /sdcard/ri-ui.xml "$OUT/ui.xml" >/dev/null 2>&1 || return 1
  python3 - "$OUT/ui.xml" "$@" <<'PY' | { read -r x y || exit 1; sh_ input tap "$x" "$y"; }
import re, sys, xml.etree.ElementTree as ET
labels = sys.argv[2:]
root = ET.parse(sys.argv[1]).getroot()
for want in labels:
    for n in root.iter("node"):
        if want in (n.get("content-desc"), n.get("text")):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                print((x1 + x2) // 2, (y1 + y2) // 2)
                sys.exit(0)
sys.exit(1)
PY
}

session() { sh_ dumpsys media_session | python3 -c '
import sys
pkg = sys.argv[1]
lines = sys.stdin.read().splitlines()
out, on = [], False
for l in lines:
    s = l.strip()
    if s == "package=" + pkg: on = True
    elif on and s.startswith("package="): break
    if on and (s.startswith("state=") or s.startswith("metadata") or s.startswith("active=")): out.append(s)
print(" | ".join(out) if out else "no session for " + pkg)
' "$PKG"; }

log "opening the player"
sh_ input keyevent KEYCODE_WAKEUP
sh_ wm dismiss-keyguard >/dev/null 2>&1 || true
sh_ am start -W -n "$PKG/.MainActivity" --ez open_player true >>"$LOG"
# A cold launch can still be loading the lessons at the first UI dump.
PLAYED=0
for _ in {1..6}; do
  sleep 2
  if tap "Play"; then PLAYED=1; break; fi
  if tap "Start learning" "Continue without both voices"; then
    log "tapped the welcome action"
    sleep 3
    sh_ am start -n "$PKG/.MainActivity" --ez open_player true >/dev/null
  fi
done
if [ "$PLAYED" = 0 ]; then
  log "FAIL could not find the Play button"
  sh_ screencap -p /sdcard/ri-fail.png
  a pull /sdcard/ri-fail.png "$OUT/fail.png" >/dev/null
  exit 1
fi
sleep 8
START_SESSION=$(session)
log "session after Play: $START_SESSION"
sh_ screencap -p /sdcard/ri-start.png && a pull /sdcard/ri-start.png "$OUT/start.png" >/dev/null
# A missing voice can leave the session in ERROR. Keep its message and the
# recovery screen so the operator can resolve it before starting a long run.
if [[ "$START_SESSION" == *"state=ERROR"* || "$START_SESSION" == *"state=PlaybackState {state=7,"* ]]; then
  log "FAIL playback reported an error before the display went to sleep. Check start.png and retry."
  exit 1
fi

log "display off (KEYCODE_SLEEP)"
sh_ input keyevent KEYCODE_SLEEP
if [ "$DOZE" = 1 ]; then
  sleep 5
  DOZE_REQUESTED=1
  sh_ dumpsys battery unplug
  log "forcing doze: $(sh_ dumpsys deviceidle force-idle | tr -d '\r')"
fi

FAILS=0
NETWORK_FAILS=0
END=$(( $(date +%s) + MINUTES * 60 ))
FIRST=""; LAST=""; FIRST_LINE=""; ADVANCED=0
while :; do
  S=$(session)
  [ -z "$FIRST" ] && FIRST="$S"
  LAST="$S"
  # A stuck sentence still has a changing clock, position and phase. Only compare the
  # prompt in "description=sentence, phase, null". The sentence can contain commas.
  if [[ "$S" == *description=* ]]; then
    LINE=${S#*description=}
    LINE=${LINE%, null}
    LINE=${LINE%, *}
    if [ -z "$FIRST_LINE" ]; then FIRST_LINE=$LINE
    elif [ -n "$LINE" ] && [ "$LINE" != "$FIRST_LINE" ]; then ADVANCED=1
    fi
  fi
  echo "$S" | grep -q 'state=PlaybackState {state=3\|state=PLAYING' || FAILS=$((FAILS + 1))
  if [ "$OFFLINE" = 1 ]; then
    NETWORK=$(default_network)
    log "default network at sample: ${NETWORK:-unknown}"
    if [ "$NETWORK" != none ]; then NETWORK_FAILS=$((NETWORK_FAILS + 1)); fi
  fi
  log "screen=$(sh_ dumpsys power | grep -m1 -o 'mWakefulness=[A-Za-z]*') idle=$(sh_ dumpsys deviceidle get deep | tr -d '\r') | $S"
  sh_ dumpsys power | grep -i "$PKG\|AudioMix\|ExoPlayer" | sed -n '1,6p' >>"$LOG" || true
  [ "$(date +%s)" -ge "$END" ] && break
  sleep $(( END - $(date +%s) < 300 ? END - $(date +%s) : 300 ))
done

log "waking the display and capturing dumpsys"
sh_ input keyevent KEYCODE_WAKEUP
sleep 2
sh_ dumpsys media_session >"$OUT/dumpsys-media_session.txt"
sh_ dumpsys audio >"$OUT/dumpsys-audio.txt"
sh_ dumpsys power >"$OUT/dumpsys-power.txt"
sh_ dumpsys activity services "$PKG" >"$OUT/dumpsys-activity-services.txt"
sh_ screencap -p /sdcard/ri-end.png && a pull /sdcard/ri-end.png "$OUT/end.png" >/dev/null
FGS=$(grep -c 'isForeground=true' "$OUT/dumpsys-activity-services.txt" || true)
if [ "$(sh_ getprop ro.build.version.sdk | tr -d '\r')" -ge 28 ]; then sh_ cmd media_session dispatch pause >/dev/null 2>&1 || true
else sh_ media dispatch pause >/dev/null 2>&1 || true; fi

log "first sample: $FIRST"
log "last sample:  $LAST"
if [ "$FAILS" = 0 ]; then log "PASS playing at every sample"; else log "FAIL $FAILS sample(s) not playing"; fi
if [ "$ADVANCED" = 1 ]; then log "PASS metadata advanced during the run"; else log "FAIL no change in the displayed sentence"; fi
if [ "$FGS" -ge 1 ]; then log "PASS foreground service running at the end"; else log "FAIL no foreground service at the end"; fi
if [ "$OFFLINE" = 1 ]; then
  if [ "$NETWORK_FAILS" = 0 ]; then log "PASS no default network at every sample"; else log "FAIL offline state unverified at $NETWORK_FAILS sample(s)"; fi
fi
log "evidence in $OUT"
((FAILS == 0 && ADVANCED == 1 && FGS >= 1 && NETWORK_FAILS == 0))
