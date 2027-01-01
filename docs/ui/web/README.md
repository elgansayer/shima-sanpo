# Web component evidence

The Japanese Islands shelf uses reusable styles for **Add sentence**, **New island** and the
passive island tags. The toolbar and cards retain their original layout, colours, names and level
labels. The baseline dropped focus to the page body when Escape dismissed **New island**. The
updated shelf puts focus back on the launching action for either dialog. If submitting replaces
the shelf, focus moves to the main content.

## Captures

The baseline is `b76a6112ae21f7929a5f4708b3b61d8abf542521`. The updated capture used a shell
with SHA-256 `1761fb1ce03a3d56ef8111bdc34a38ccbad55ff7b484cae0e94950041deeb5c6`.
Both builds used headless Google Chrome 159.0.8154.112 on Linux, Node 24.15.0, English (UK),
Europe/London, the same installed fonts including Noto Sans and Noto Sans CJK JP, reduced motion
and clean browser profiles. A fixture installed the Japanese course compiled from repository data
into each test profile. The shelf captures precede the test's edit to that profile.

| State | CSS viewport | Before | After |
| --- | --- | --- | --- |
| My islands, dark | 1280 × 900 | [PNG](before/wide-dark.png) | [PNG](after/wide-dark.png) |
| My islands, light | 1280 × 900 | [PNG](before/wide-light.png) | [PNG](after/wide-light.png) |
| My islands, light | 390 × 844 | [PNG](before/narrow-light.png) | [PNG](after/narrow-light.png) |
| Extra practice, dark | 390 × 844 | [PNG](before/narrow-dark-extra.png) | [PNG](after/narrow-dark-extra.png) |
| My islands, light, 2× scale | 640 × 450 | [PNG](before/zoom-light.png) | [PNG](after/zoom-light.png) |

All five shelf pairs are byte-identical. The 2× configuration halves both CSS viewport dimensions
and doubles the device scale factor, keeping the same 1280 × 900 physical capture. The test
asserts that the layout viewport shrinks, the action label doubles in physical pixels, both
action labels fit inside their controls and the page has no horizontal overflow. This exercises
the reflow and magnification of a 200% layout. Browser toolbar zoom and other browser engines
were outside this run.

The [dark gallery](after/gallery-dark.png) shows a selected action, a focused long label, disabled
audio and a narrow tag. The [light gallery](after/gallery-light.png) uses the same examples and
the light website palette. The web shelf uses neutral tags and keeps its existing level artwork.

## Browser checks

- Keyboard traversal and Enter open the builder, focus its labelled Close control and allow Escape
  from the scrolled dialog. The updated build returns focus to **New island**.
- Chrome exposes **Add sentence** as a named button. Saving through its existing form retains the
  test sentence across reload. Opening **N4 connections** preserves the selected island across reload.
- Serving beneath `/nested/app/` keeps the inlined theme tokens and styles available after disconnecting
  the browser and reloading from the service worker. The gallery stays out of published navigation
  and assets and uses no learner state.
- The test checks the computed 6:1 body/action text floor, 4.5:1 for tag ink and 3:1 for the focus
  outline in dark and light. The low-contrast idle borders remain the site's decorative edges.
  Gallery actions also show selected state in text, expose `aria-pressed` and skip the disabled
  action during Tab traversal.

This run covers Chromium's accessibility tree and keyboard input. It does not provide manual
screen reader or low-vision user testing.

## Reproduce the comparison

From the repository root, with Git, Node 24 and `google-chrome` installed, build the baseline
outside the checkout and run the same browser path for both versions.

```sh
cache=$(mktemp -d "${XDG_CACHE_HOME:-$HOME/.cache}/renshuu-web-compare.XXXXXX")
mkdir -p "$cache/base"
git archive b76a6112ae21f7929a5f4708b3b61d8abf542521 web dictionary | tar -x -C "$cache/base"
(cd "$cache/base/web" && node build.mjs)
(
  cd web
  RI_UI_BASE_DIST="$cache/base/web/dist" RI_UI_CAPTURE="$cache/before" node --test tests/ui-browser.test.mjs
  RI_UI_CAPTURE="$cache/after" node --test tests/ui-browser.test.mjs
)
```

`RI_UI_BASE_DIST` selects the baseline shell and expects the original focus behavior. Without it,
the test builds the current web app and checks the updated shelf and gallery. Captures are written
only when `RI_UI_CAPTURE` is set.
