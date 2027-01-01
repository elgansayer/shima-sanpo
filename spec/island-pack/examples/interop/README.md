# KanaPanel interchange probes

The Japanese and Thai version 1 fixtures come from KanaPanel's production
`toIslandPacks` and `stringifyIslandPack` functions. They contain original
synthetic text and context identifiers dedicated to CC0 1.0.
[CC0 terms](../../../display/COPYING)

Generate the fixtures from a standalone KanaPanel checkout at
[`b3cebbc5`](https://github.com/elgansayer/KanaPanel/commit/b3cebbc5b82e90effcf4ba30264226436d2ea674)
with `npx tsx scripts/make-island-interop-examples.ts OUTPUT_DIRECTORY`.
Copy the generated files into this directory and update their `SHA256SUMS`
entries. The tests exercise the copied files without a sibling checkout.

- `kanapanel-ja-v1.json` is the baseline Japanese pack. Its separately
  generated Anki output is `kanapanel-ja-v1.anki.txt`.
- `kanapanel-ja-replay-v1.json` differs only in the export timestamp.
- `kanapanel-ja-amended-v1.json` preserves the IDs and changes a meaning.
- `kanapanel-th-v1.json` is a real Thai v1 export. Japanese-only v1 readers
  should reject the complete file and preserve the library.
- `kanapanel-th-v2-probe.json` is a test-only version 2 writer probe with
  Thai original text, a marked Latin representation and an English meaning.
  The version 1 production export remains available.
