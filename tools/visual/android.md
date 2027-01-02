# Android gallery captures

The Android workflow reuses the debug APK built for the [#79 emulator jobs](../../.github/workflows/android.yml). The gallery runs in the debug-only `:ui_gallery` process and uses its built-in examples without opening a course or a learner profile. The activity keeps the app's Material 3 typography and the system image supplies its default and Japanese fallback fonts.

| Capture | Portrait display at 440 dpi | System font | Gallery controls |
| --- | --- | --- | --- |
| `light.png` | 1080 × 2280, about 393dp wide | 1.0 | Light, 100%, primary action focused by Tab |
| `black-large.png` | 880 × 1980, 320dp wide | 2.0 | White on black, 150%, primary action focused by Tab |
| `black-large-tags.png` | 880 × 1980, 320dp wide | 2.0 | Same settings, scrolled down to the tags and level filters |

The capture requires an en-US Android 15 Google APIs x86_64 system image, API 35 revision 9, build `AE3A.240806.043/12960925`. CI starts a fresh Pixel 7 AVD with the SwiftShader graphics backend. The script disables system animations, uses the visible gallery controls and captures only after three successive frames agree. It crops the status and navigation bar rectangles reported by Android because the time and other system icons vary. The comparison checks every pixel between those bars, including the gallery's layout and focus indicator.

Use JDK 21 and the Android 37.2 compile SDK to build the debug APK. Create a disposable Pixel 7 AVD with the Android 15 runtime already installed. The capture script changes the AVD's font, display and animation settings and installs the APK. Discard that AVD when finished.

```sh
make build
printf 'no\n' | avdmanager create avd -n shima-gallery -d pixel_7 \
  -k 'system-images;android-35;google_apis;x86_64'
emulator -avd shima-gallery -port 5560 -no-window -gpu swiftshader_indirect \
  -no-snapshot -noaudio -no-boot-anim -camera-back none
```

After Android boots, run from the repository root in a separate terminal with the dependencies from `tools/visual/requirements.txt` installed.

```sh
export ANDROID_SERIAL=emulator-5560
out=$(mktemp -d "${XDG_CACHE_HOME:-$HOME/.cache}/shima-gallery-android.XXXXXX")
python3 tools/visual/android.py "$out/actual" android/app/build/outputs/apk/debug/app-debug.apk
python3 tools/visual/compare.py tools/visual/expected/android "$out/actual" "$out/comparison"
```

If the pinned runtime is unavailable, the capture exits with status 2 and records the reason in `runtime.txt`. CI uploads its failure evidence with the capture and comparison output. For a deliberate visual change, inspect the expected, actual and diff side by side before copying the approved PNGs into `tools/visual/expected/android`. Rerun the suite from a fresh emulator and review the image changes with the source change. Treat updates to the Android system image or graphics settings as changes to the capture environment and review every affected image.
