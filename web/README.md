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

If startup island storage fails, Create remains available for local manual
editing. Saving reports the storage error, and **Retry island loading** retries
the library connection.

## First-run appearance

After choosing a learning language, learners can preview a theme, accent colour,
app text size and interface size. The default is Standard interface spacing and
100% app text size, which follow the browser’s text and zoom settings. Compact
reduces spacing and Large adds room. Learners can skip this step or change these
preferences later from Settings in the library or Japanese course.

## Component gallery

From `web/`, run `python3 -m http.server 17644 --bind 127.0.0.1` and open
`http://127.0.0.1:17644/gallery/`. The gallery uses local examples and source styles.
The production build leaves it out of `dist/`. Run `node --test tests/ui-browser.test.mjs`
from `web/` for the shelf and gallery checks with Google Chrome.
