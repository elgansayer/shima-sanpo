# Android runtime evidence

The Islands pilot uses the real app and its Japanese course fixture. The baseline app APK was built from `b76a6112ae21f7929a5f4708b3b61d8abf542521`. The implementation APK uses the Android production sources in `47db17c1be9c4afacad17986782e8f0f8824a2c8`. The Android checks include the generated-color source rule in `58abd18354cc1d3c0e606640fe1cc3b9b31fafbf`. Both app APKs ran with the same debug instrumentation APK and the same course database. Builds used OpenJDK 21 and Android SDK 37.2.

## Islands pilot

| View | Comparable captures |
| --- | --- |
| N4 selected in portrait | [Light and White on black at normal and large text](portrait-levels.png) |
| N4 selected in landscape | [Light and White on black at normal and large text](landscape-levels.png) |
| My islands action at 320dp | [New island with White on black and large text](personal-action.png) |

The fresh Android API 37 x86_64 emulator used an en-US locale, 440dpi and the same font and course state in both builds. Its 1080×2280 default display is 393dp on the short side. An 880×1980 override makes the short side 320dp. Both display sizes were exercised in portrait and landscape. Normal text used Android font scale 1.0 and app text 100%. Large text used Android font scale 2.0 and app text 150%. The measured screenshot dimensions confirmed each orientation.

`IslandsComponentsTest` passed in all eight configurations on each APK. It selects N4, checks the selected radio semantics, confirms the app's level setting updates, selects My islands and opens New personal island. My islands leaves the stored course level at N4. The selected chip has a tick as well as color, the buttons keep their visible names, and the long title reflows and scrolls at large text. The 16 settled N4 and My islands pairs matched exactly in RGB below the Android status bar. Earlier captures during opening and voice checks had differing app states and were excluded. The emulator was offline and had no usable Japanese voice, so the settled UI shows **Read island** alongside **Audio help**. Playback was outside this pilot.

## Gallery

[Light, keyboard focus and White on black](gallery.png)

The gallery opened in its debug process on the same emulator. Its activity appears in the debug merged manifest and is absent from the release merged manifest. Keyboard traversal reached the two theme and size groups, then the primary action. Enter activated it and updated the visible status. Tab reached the secondary action and skipped the disabled action. The debug accessibility hierarchy reports the unavailable action as disabled. The screenshot shows the two-color focus ring around the primary action. I used the native emulator and did not run a desktop Compose preview or a TalkBack listening session.

## Reproduce

From the repository root, use JDK 21, the Android SDK and a fresh isolated emulator. Select its serial before installing either APK. Use [the gallery launch steps](../README.md#open-the-galleries-and-run-checks) to open the debug fixture.

For comparable Islands captures, build the debug app and the debug instrumentation APK. Keep a copy of the debug app at each tested revision. Install the same instrumentation APK for both revisions so that the course fixture and test steps are identical. `CourseTestRunner` seeds the fixture. Use the following for a White on black capture at 320dp in portrait. Set the emulator density to 440dpi before using the pixel dimensions below.

```sh
make build
android/gradlew -p android :app:assembleDebugAndroidTest
adb -s "$SERIAL" install -r android/app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$SERIAL" shell wm density 440
adb -s "$SERIAL" shell wm size 880x1980
adb -s "$SERIAL" shell wm fixed-to-user-rotation enabled
adb -s "$SERIAL" shell wm set-ignore-orientation-request true
adb -s "$SERIAL" shell wm user-rotation lock 0
adb -s "$SERIAL" shell settings put system font_scale 2.0
adb -s "$SERIAL" shell am instrument -w --no-window-animation \
  -e class com.elgansayer.shimasanpo.IslandsComponentsTest \
  -e uiTheme black -e uiTextScale 150 -e uiCapture true \
  com.elgansayer.shimasanpo.test/com.elgansayer.shimasanpo.CourseTestRunner
adb -s "$SERIAL" exec-out run-as com.elgansayer.shimasanpo cat cache/ui-pilot-levels.png > levels.png
adb -s "$SERIAL" exec-out run-as com.elgansayer.shimasanpo cat cache/ui-pilot-personal.png > personal.png
```

Use rotation 1 for landscape. For normal text use 1080×2280, font scale 1.0 and app text 100%. Pass `-e uiTheme light` for Light. Compare the app pixels below the status bar and inspect both selected chips and button labels. The capture is stored only in the debug app cache and can be removed with the isolated emulator.
