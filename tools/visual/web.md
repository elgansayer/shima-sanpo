# Browser gallery visual regression

The snapshots use the fixtures in the isolated [web gallery](../../web/gallery/index.html).
The [#93 captures](../../docs/ui/web/README.md) are the visual reference for the
actions and tags. The automated baseline uses headless Chromium 141.0.7390.37
inside the Linux AMD64 image in `web-image.txt`. The image digest pins the
browser, rendering libraries, system fonts and font configuration. The gallery
runs with the English (UK) locale, Europe/London time zone and a fresh browser
profile. It serves only local repository files and loads no learner data.

| Cases | CSS viewport | Device scale | PNG |
| --- | --- | --- | --- |
| `wide-light`, `wide-dark` | 800 × 720 | 1× | 800 × 720 |
| `narrow-2x-light`, `narrow-2x-dark` | 320 × 760 | 2× | 640 × 1520 |

The narrow cases use the same viewport-and-scale method as #93 to model browser
zoom. They cover wrapping at 320 CSS pixels and double the physical text size
compared with 1× rendering. A real keyboard sequence selects **Pin island** and
moves focus past the disabled action to the long Japanese label. The full page
viewport is captured with reduced motion after fonts and focus have settled.
Headless mode keeps browser chrome outside the capture. All content pixels
participate in the comparison.

## Reproduce locally

From the repository root, with Docker and Python 3 installed, run the following
commands. Save the run directory for inspection.

```sh
run=$(mktemp -d "${XDG_CACHE_HOME:-$HOME/.cache}/shima-visual-web.XXXXXX")
python3 -m venv "$run/venv"
"$run/venv/bin/python" -m pip install -r tools/visual/requirements.txt

capture_web_gallery() {
  output=$1
  shift
  mkdir -p "$output"
  docker run --platform linux/amd64 --rm --network none --user "$(id -u):$(id -g)" \
    -v "$PWD:/src:ro" -v "$output:/out" -w /src \
    "$@" "$(cat tools/visual/web-image.txt)" node tools/visual/web.mjs /out
}
compare_web_gallery() {
  "$run/venv/bin/python" tools/visual/compare.py tools/visual/expected/web "$1" "$2"
}
capture_web_gallery "$run/first"
compare_web_gallery "$run/first" "$run/first-report"
capture_web_gallery "$run/second"
compare_web_gallery "$run/second" "$run/second-report"
diff -qr "$run/first" "$run/second"
```

A missing image, browser or Docker runtime leaves the check unverified. The
capture script prints an explicit error and exits 2 when the browser executable
is absent. The CI job records setup and capture failures.

## Verify detection

Using the functions and directory above, mount a copy of the gallery stylesheet
with a thicker focus ring for the long action. The comparison must exit 1. Inspect
the expected, actual and diff PNGs under `regression-report`.

```sh
cp web/gallery/gallery.css "$run/regressed.css"
printf '\nbutton#long-action:focus-visible { outline-width: 6px !important; }\n' >> "$run/regressed.css"
capture_web_gallery "$run/regression" -v "$run/regressed.css:/src/web/gallery/gallery.css:ro"
compare_web_gallery "$run/regression" "$run/regression-report"
```

## Review a baseline update

Capture the intended change in a fresh directory, compare it with
`tools/visual/expected/web` and inspect every expected, actual and diff image.
Check both themes, keyboard focus and legibility at both widths. Replace only the
PNG files that correspond to approved changes. Include the rendering revision,
reason for the change and the comparison results in the PR so reviewers can
approve the new images. Run the capture and comparison again after copying the
approved images. CI never writes to the committed baseline directory.
