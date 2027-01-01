# AGENTS.md

## Finish goals and pull requests

Own each goal and pull request through completion. After publishing a PR,
monitor required CI and reviews on its latest revision. Diagnose failures, fix
them, push the fixes, rerun the affected checks, and address review feedback.
Keep following up while checks or reviews are pending.

Once checks and reviews pass, merge when authorized and verify the merge and
the disposition of linked issues. Keep goals open until every requested
deliverable is verified, including merge and issue closure where required.
If an external blocker prevents progress, record the exact blocker and what
will let work resume. Keep the affected goal or PR open and respect all
review, merge, release, and authorization gates.

## Design context

For interface work, [DESIGN.md](DESIGN.md) describes the current Android UI.
[Design memory](android/docs/DESIGN-MEMORY.md) links the original brief, research,
trade-offs, test evidence and the method for applying these ideas to a different app.

## Verification gate

Run `.factory/verify.sh` from the repository root before finishing any change.
It must exit zero and end with `FACTORY VERIFY PASS`; a change must leave it
green. The script writes nothing into the checkout (the website build runs in
a temporary copy).

What it checks, offline:

1. `SHA256SUMS`: every tracked file it lists matches its recorded hash.
2. UI tokens: the Node generator checks the Kotlin and CSS adapters and the `DESIGN.md` mirror.
3. Web tests: `node --test tests/*.mjs` inside `web/` (the README command).
4. Server tests: `node --test *.test.mjs` inside `server/`.
5. Web build: `node build.mjs` in a temporary copy of `web/`.
6. Android tooling: Python syntax check of `android/tools/*.py` via `ast.parse`.

What it deliberately skips on a host without the toolchain:

- Gradle checks (`make test`, `make build`, `make test-device`) need
  `ANDROID_HOME` and JDK 21; this host has no Android SDK and runs JDK 25.
- `make test-publish` needs `uv` and downloaded `google-auth`, `requests` and
  `cryptography` packages.
- Never run `node extract.mjs` as a check: it rewrites tracked `data/`.

If you change a file covered by `SHA256SUMS`, update its checksum line there
and make sure the gate stays green.
