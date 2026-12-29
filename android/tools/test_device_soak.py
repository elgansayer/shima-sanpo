"""Exercise device-soak.sh with a simulated clock and an isolated adb fixture."""
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("device-soak.sh").resolve()
FIXTURE = r"""
clock=0
scenario=$2
sleep() { clock=$((clock + $1)); }
date() { if [ "$1" = +%s ]; then echo "$clock"; else command date "$@"; fi; }

# Never select a host device. Record calls even inside command substitutions.
adb() { echo 'unexpected adb call' >&2; exit 99; }
ADB=fake_adb
fake_adb() {
    echo "$*" >> calls
    case "$*" in
        "shell getprop ro.build.version.sdk") echo 37 ;;
        "shell settings get global wifi_on") echo 0 ;;
        "shell settings get global mobile_data") echo 1 ;;
        "shell dumpsys connectivity")
            network=none
            if [ "$scenario" = unknown ]; then echo 'no data'; return; fi
            if [ "$scenario" = online ] || { [ "$scenario" = reconnect ] && [ "$clock" -gt 50 ]; }; then
                network=100
            fi
            echo "Active default network: $network"
            ;;
        "shell dumpsys package "*) echo versionName=1.0 ;;
        "pull /sdcard/ri-ui.xml "*)
            if [ "$scenario" = cold ] && [ "$clock" -lt 4 ]; then
                echo '<node text="Loading"/>' > "$3"
            elif [ "$scenario" = cold ] && ! grep -qx 'shell input tap 10 10' calls; then
                echo '<node text="Start learning" bounds="[0,0][20,20]"/>' > "$3"
            else
                echo '<node text="Play" bounds="[20,20][40,40]"/>' > "$3"
            fi
            ;;
        "shell dumpsys power") echo mWakefulness=Asleep ;;
        "shell dumpsys activity services "*) echo isForeground=true ;;
        "shell dumpsys media_session")
            line='Yes, I did'
            phase=Listen
            if [ "$clock" -gt 50 ]; then
                phase=Answer
                if [ "$scenario" != stuck ]; then line='Yes, I can'; fi
            fi
            echo "package=$PKG.preview"
            echo 'state=PlaybackState {state=2}'
            echo "package=$PKG"
            if [ "$scenario" = missing ]; then
                echo 'state=PlaybackState {state=ERROR(7), error=No offline Japanese voice is installed.}'
                return
            fi
            echo "state=PlaybackState {state=3, position=$clock}"
            echo "metadata: description=$line, $phase, null"
            ;;
    esac
}
source "$1" --offline --doze -m 1 --out "$PWD"
"""


class DeviceSoakTest(unittest.TestCase):
    def simulate(self, scenario, expected=1):
        with tempfile.TemporaryDirectory() as temp:
            run = subprocess.run(
                ["bash", "-c", FIXTURE, "fixture", SCRIPT, scenario],
                cwd=temp, capture_output=True, text=True, timeout=10,
            )
            self.assertEqual(run.returncode, expected, run.stdout + run.stderr)
            calls = (Path(temp) / "calls").read_text()
            self.assertNotIn("shell svc wifi", calls)
            self.assertIn("shell svc data disable", calls)
            self.assertIn("shell svc data enable", calls)
            self.assertEqual("deviceidle force-idle" in calls, "deviceidle unforce" in calls)
            return run.stdout

    def test_two_distinct_prompts_with_commas(self):
        output = self.simulate("advance", expected=0)
        self.assertIn("PASS playing at every sample", output)
        self.assertIn("PASS metadata advanced", output)
        self.assertEqual(output.count("default network at sample: none"), 2)

    def test_cold_launch_waits_for_welcome_and_player(self):
        output = self.simulate("cold", expected=0)
        self.assertEqual(output.count("tapped the welcome action"), 1)
        self.assertIn("PASS playing at every sample", output)

    def test_connectivity_is_checked_before_play(self):
        for scenario in ("online", "unknown"):
            with self.subTest(scenario=scenario):
                output = self.simulate(scenario)
                self.assertIn("FAIL cannot verify offline playback", output)
                self.assertNotIn("opening the player", output)

    def test_network_returns_during_playback(self):
        self.assertIn("FAIL offline state unverified at 1 sample", self.simulate("reconnect"))

    def test_missing_voice_stops_before_sleep(self):
        output = self.simulate("missing")
        self.assertIn("No offline Japanese voice", output)
        self.assertIn("FAIL playback reported an error", output)
        self.assertNotIn("KEYCODE_SLEEP", output)

    def test_changed_phase_and_clock_are_not_progress(self):
        self.assertIn("FAIL no change in the displayed sentence", self.simulate("stuck"))


if __name__ == "__main__":
    unittest.main()
