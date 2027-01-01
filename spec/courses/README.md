# Course distribution

Android and web use the [public HTTPS catalog](https://elgansayer.github.io/shima-courses/catalog.json).
No account, VPN or Tailscale installation is required. The dedicated
[course site](https://github.com/elgansayer/shima-courses) serves the catalog and
immutable payloads. Browsing fetches the catalog. A confirmed download fetches the
selected file. Personal islands and review records stay local.

## Generate

Use JDK 21, Android SDK 37.2, Node.js, eSpeak NG and LAME from the repository root.

```sh
out="$HOME/.cache/shima-courses/release"
android/gradlew -p android :app:generateContentDb
node spec/courses/build.mjs "$out" android/app/build/generated/contentAssets/content
```

Omit the final argument for only the Spanish fixture and starter packs.
The build creates a version 1 catalog with relative paths under the same HTTPS
origin. Each entry includes its course ID, revision, schema, capabilities,
languages, size in bytes and SHA-256. For the Japanese course the default file
is the Android SQLite database. The separate web file contains JSON compiled
from the same repository curriculum. The database's embedded content digest
is distinct from the SHA-256 of the distributed file.

## Publish

Generate the full catalog including Japanese content before publishing.
Verify the files first, then deploy with Git credentials for the course repository.

```sh
python3 spec/courses/publish.py "$out"
python3 spec/courses/publish.py "$out" --deploy
```

The publisher checks the manifest, filenames, sizes and SHA-256 values. It pushes
one static snapshot with the manifest and its declared payloads to the course
repository. Older payloads remain available to clients with cached catalogs.
After the Pages deployment completes, compare the live manifest with the generated
file and run the browser check below. To roll back, publish the previous release
directory again. Monitor [Pages limits](https://docs.github.com/en/pages/getting-started-with-github-pages/github-pages-limits)
as the library grows.

The private VPS copy remains available to maintainers. Public clients use only
the origin in `web/src/library.mjs` and `Library.kt`.

## Coverage

The language list combines the 2026 [speaker ranking](https://www.visualcapitalist.com/ranked-the-worlds-most-spoken-languages-in-2026/)
and [Duolingo study ranking](https://blog.duolingo.com/2026-year-in-review/), plus Thai,
Russian, Turkish, Vietnamese, Dutch, Polish, Swedish, Greek, Swahili, Ukrainian and Welsh.
The Duolingo ranking measures its own learners. The 25 basics packs have five shared
prompts with meanings in all 25 languages. Each idiom pack has two expressions with
English and French explanations. These starter lessons and menu translations are drafts
pending language review. Keep row and item order stable in lessons.txt because starter IDs
include the position within a set.

Shared menu labels live in `web/locales/interface.txt`. Android-only library labels
live in `spec/courses/android-interface.txt` and playback actions in `spec/courses/actions.txt`.
Run `node spec/courses/locales.mjs` to regenerate Android resource files. Run
`node web/build.mjs` to rebuild the browser shell. The new menus have their own
locale selector. Existing Japanese activity screens retain their previous interface.

## Rehearse

Use a dedicated emulator, as Gradle removes the instrumented app at the end.
The instrumentation APK alone includes a Japanese installation fixture.
On the library screen enter `es` and `fr`, find courses and confirm Saludos.
Open the island, change the interface language, tap a word on either line,
listen and review. For a personal island use one row per item, separating the
text and optional meaning with a vertical bar. Export before clearing app data.
Browser persistence depends on the browser profile and available storage.

For the Chromium check serve `web/dist` on loopback port 17644, then run
`python3 web/tools/library_browser.py` with Playwright and Chromium installed.
The check uses the public catalog, simulated speech boundaries and real offline MP3 playback.

Revision 2 of the starter lessons and Spanish fixture includes synthetic speech.
The generator renders the supplied text and translations locally. Aligned text
uses individual segments and timing from the rendered sample counts. The
Japanese curriculum database and web equivalent still use their own audio
workflow. Assess pronunciation and pauses with speakers of each language
before public distribution.
