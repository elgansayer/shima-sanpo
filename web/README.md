# Web app build and publish

From this directory, use Node 24 to build and test the site.

```sh
node build.mjs
node --test tests/*.mjs
```

Publish the complete generated `dist/` directory as the site root. Git tracks
the generated `dist/index.html` and `dist/worker.js`. The build also generates
the resources they load.

- `dist/course/ja.js` is the Japanese course. It uses the same checked-in
  curriculum sources as Android and can load from the published site directly.
- `dist/assets/` contains the app's icon and day and night bay illustrations.
- `dist/dictionary/` contains shared dictionary packs and their manifests from
  `../dictionary/`.

The service worker installs the shell and shared artwork for offline use.
The Japanese course is cached when a learner first opens it. Dictionaries load
when used or downloaded, and previously cached learning material stays on the
device through a shell update. Online navigation requests the latest shell.

## Text and display

The browser library and Japanese course use the same text size, weight, font
and motion preferences. Text settings can also be opened inside the Japanese
player while listening. The island reader has independent sizes for original
text, reading aids and translations. Existing translation sizes follow their
previous reading-aid size until the reader adjusts either one. The Japanese
player can hide its optional English transcript behind a disclosure and resize
it independently. English-only listening and recall keep their prompts. The
Japanese player also has independent romaji and furigana switches and sizes.
The initial switches follow the existing Japanese writing preferences. White,
dark and yellow high-contrast choices follow Shima's Android palettes, and
Reduce motion works alongside the browser's system preference.
Regular weight and visible meanings preserve previous rendering.
Resetting text leaves appearance, playback and progress intact. Japanese
course line size still round-trips in the existing course backup. The new
browser display preferences stay on this device.

The optional Atkinson Hyperlegible Next and BIZ UDPGothic faces are WOFF2
copies of this repository's OFL fonts in `android/app/src/main/res/font/`.
Refresh the browser copies using FontTools 4.61.1's `fontTools.ttLib.woff2
compress` command and keep the original OFL notices beside the assets.
The fonts load on selection. The site caches them when possible and uses the
system fallback while they load or when they are unavailable offline.

If startup island storage fails, Create remains available for local manual
editing. Saving reports the storage error, and **Retry island loading** retries
the library connection.

<<<<<<< HEAD
## First-run appearance

After choosing a learning language, learners can preview Compact, Comfortable,
Spacious and Easy Reading presets, or choose Custom. Comfortable keeps Standard
interface spacing and 100% app text size, which preserve the browser’s text and
zoom settings. Learners can skip appearance setup and optionally select a level,
main goal and daily practice time.

Settings in the library and Japanese course have remembered expandable sections.
Fine-tune appearance includes separate interface, menu, study, translation and
furigana sizes, line and card spacing, and icon size. The Aa control in readers
changes reading settings without restarting playback. List/grid, tablet split
view, desktop reading width and sidebar width are device preferences.

Export appearance creates a version 1 `language-apps-appearance` JSON file.
Import checks known appearance values before applying them, keeps settings left
out of a partial file, and leaves learning preferences, content, progress and
device layout choices in place.

||||||| 5d0509b
=======
The [study UX audit](docs/SHARED-UX-AUDIT.md) lists the repeated browser checks and their limits.

>>>>>>> pr108
## Component gallery

From `web/`, run `python3 -m http.server 17644 --bind 127.0.0.1` and open
`http://127.0.0.1:17644/gallery/`. The gallery uses local examples and source styles.
The production build leaves it out of `dist/`. Run `node --test tests/ui-browser.test.mjs`
from `web/` for the shelf and gallery checks with Google Chrome.
