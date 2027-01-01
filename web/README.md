# Web app build and publish

The checked-in `dist/index.html` and `dist/worker.js` are generated shell files. The app also needs dictionary files under `dist/dictionary/`; those files are generated from the shared, checked-in `../dictionary/` source and are intentionally ignored in Git to avoid duplicate data.

From this directory, run:

```sh
node build.mjs
node --test tests/*.mjs
```

Publish the complete generated `dist/` directory as the site root. A clean checkout's committed `dist/` alone is incomplete: the service worker installs the Japanese common dictionary, its teaching supplement, the dictionary registry, and optional-pack manifests from `dist/dictionary/`. The build copies these files and all registered optional pack assets from `../dictionary/` into `dist/dictionary/`.

If startup island storage fails, Create remains available for local manual editing. Saving reports the storage error, and **Retry island loading** retries the library connection.

## Component gallery

From `web/`, run `python3 -m http.server 17644 --bind 127.0.0.1` and open
`http://127.0.0.1:17644/gallery/`. The gallery uses local examples and source styles.
The production build leaves it out of `dist/`. Run `node --test tests/ui-browser.test.mjs`
from `web/` for the shelf and gallery checks with Google Chrome.
