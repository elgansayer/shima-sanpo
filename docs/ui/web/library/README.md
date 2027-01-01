# Web Library component evidence

The baseline is commit `11d452bbbacfe4bc6b42919c29551c15898c3148`. The updated
shell has SHA-256 `f2519a59ff8070dacb8a81b0c02b3ca03b967d17776b0c132929a2afc70c4650`. Both builds used Google Chrome 159.0.8154.112
on Linux, Node 24.15.0, English (UK), Europe/London, reduced motion and fresh
browser profiles. The site ran on loopback beneath `/nested/app/`. The course
catalog and Spanish lesson were fetched from the published course site.

| State | Theme | CSS viewport | Before | After |
| --- | --- | --- | --- | --- |
| Spanish selected in the language chooser | Light | 1280 × 900 | [PNG](before/chooser-wide-light.png) | [PNG](after/chooser-wide-light.png) |
| Spanish selected in the language chooser | Dark | 390 × 844 | [PNG](before/chooser-narrow-dark.png) | [PNG](after/chooser-narrow-dark.png) |
| Spanish selected in the language chooser, 2× scale | Light | 640 × 450 | [PNG](before/chooser-zoom-light.png) | [PNG](after/chooser-zoom-light.png) |
| Language search with no matches | Dark | 390 × 844 | [PNG](before/no-matches-narrow-dark.png) | [PNG](after/no-matches-narrow-dark.png) |
| Course catalog with Start lesson focused | Light | 1280 × 900 | [PNG](before/catalog-wide-light.png) | [PNG](after/catalog-wide-light.png) |
| Course catalog with Start lesson focused | Dark | 390 × 844 | [PNG](before/catalog-narrow-dark.png) | [PNG](after/catalog-narrow-dark.png) |
| Course catalog with Start lesson focused, 2× scale | Light | 640 × 450 | [PNG](before/catalog-zoom-light.png) | [PNG](after/catalog-zoom-light.png) |
| Downloaded course with Continue lesson focused and line 2 selected | Light | 1280 × 900 | [PNG](before/resume-wide-light.png) | [PNG](after/resume-wide-light.png) |
| Downloaded course with Continue lesson focused and line 2 selected | Dark | 390 × 844 | [PNG](before/resume-narrow-dark.png) | [PNG](after/resume-narrow-dark.png) |
| Downloaded course with Continue lesson focused and line 2 selected, 2× scale | Light | 640 × 450 | [PNG](before/resume-zoom-light.png) | [PNG](after/resume-zoom-light.png) |

The 2× configuration halves the CSS viewport and doubles the device scale, as
in the [Islands pilot](../README.md). It keeps the physical capture at 1280 × 900,
magnifies the text and exercises the narrower layout. The captures scroll to
the control when necessary. The layouts had no horizontal overflow.

## Real course check

1. Start with a fresh profile. Tab to **Search languages**, enter `zzzz`, and
   verify the no-match message and disabled Continue. Search for **Spanish**,
   tab to the choice and press Enter. Chrome exposes the button as **Spanish
   español** and reports it as pressed. The checkmark and Spanish status text
   show the selection.
2. Tab to **Continue** and press Enter. For the retry check, fail the first
   catalog request using Chrome DevTools Protocol, then let the real request
   through. Activate **Try again** with the keyboard. In the updated Library,
   focus moves to the **Start lesson** action. In both builds, the action takes
   keyboard focus with a visible outline. The updated catalog includes
   **Idioms · Modismos** in that card's download button name.
3. Activate **Start lesson** for **Basics · Lo básico**. The published Spanish
   basics payload returned HTTP 200, and focus moved to the reader heading.
   Select **Next**, then close the lesson using the keyboard. The updated
   Library returns focus to **Continue lesson**.
4. Reload. The shelf displays **Line 2 / 5**, and **Gracias.** is visibly
   highlighted and marked as the current step. Tab to **Continue lesson**, set
   the browser offline and press Enter. The heading receives focus and shows
   **Lo básico · 2 / 5**. No second course payload was fetched.

The Chrome run used keyboard input and its accessibility tree. Screen reader
testing and other browser engines were outside its scope.
