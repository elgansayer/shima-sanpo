# Shared display samples

`display-samples.v1.json` is an unmodified copy of KanaPanel's original
synthetic test samples. The source is
[`src/ui/foundations/display-samples.v1.json`](https://github.com/elgansayer/KanaPanel/blob/b98610ef77c906b2c8d1f7aaa3a8c35af3339134/src/ui/foundations/display-samples.v1.json)
at commit `b98610ef77c906b2c8d1f7aaa3a8c35af3339134`. Version 1 has SHA-256
`68bd0e2ee052bde19afba496fbc43df4798e902048f963bb8fb51a99abcf92c2`.
The sample file is covered by the source's GNU AGPL v3 in [COPYING](COPYING).
The samples are for tests and are excluded from the web distribution.

To update the file after changing its canonical source, run
`git -C <KanaPanel-clone> show <commit>:src/ui/foundations/display-samples.v1.json > spec/display/display-samples.v1.json`
from this repository. Update the source reference and recorded SHA-256, then
run `node --test web/tests/ui-browser.test.mjs` and Shima's Android display tests.
Both consumers read the same bytes with their own platform adapters.
