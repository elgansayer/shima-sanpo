#!/usr/bin/env bash
# Shima Sanpo repository verification gate. Run from the repository root.
#
# Checks what can run offline on this host:
#   1. SHA256SUMS         - tracked files match their recorded checksums.
#   2. UI tokens         - generated Kotlin/CSS and the DESIGN.md mirror match the source.
#   3. web tests          - node --test web/tests/*.mjs (the README's test command).
#   4. server tests       - node --test server/*.test.mjs (no network beyond 127.0.0.1).
#   5. web build          - node build.mjs in a temporary copy, so tracked web/dist
#                           stays untouched, then verify the generated index.html.
#   6. android tooling    - Python syntax check of android/tools/*.py without
#                           creating __pycache__.
#
# Deliberately skipped (not available/compatible on this host):
#   - Gradle (make test, test-device, build): no Android SDK (ANDROID_HOME),
#     and this host has JDK 25, not JDK 21.
#   - make test-publish: requires uv and network-installed google-auth/requests/
#     cryptography packages, plus android/tools depends on those at import time.
#   - node extract.mjs: it rewrites tracked data/, so it is not a check.
#
# Exits non-zero on any failed check; exits zero only when all stages pass.
set -euo pipefail

cd "$(dirname "$0")/.."

echo "== checksums =="
sha256sum -c SHA256SUMS

echo "== UI tokens =="
node design/ui-tokens.mjs --check

echo "== web tests =="
if command -v node >/dev/null 2>&1; then
  (cd web && node --test tests/*.mjs)
else
  echo "SKIP: node not found"
fi

echo "== server tests =="
if command -v node >/dev/null 2>&1; then
  (cd server && node --test *.test.mjs)
else
  echo "SKIP: node not found"
fi

echo "== web build =="
if command -v node >/dev/null 2>&1; then
  mkdir -p "${XDG_CACHE_HOME:-$HOME/.cache}"
  tmp=$(mktemp -d "${XDG_CACHE_HOME:-$HOME/.cache}/shima-verify.XXXXXX")
  trap 'rm -rf "$tmp"' EXIT
  cp -r web "$tmp/web"
  cp -r dictionary "$tmp/dictionary"
  node "$tmp/web/build.mjs"
  test -s "$tmp/web/dist/index.html"
else
  echo "SKIP: node not found"
fi

echo "== android tooling syntax =="
if command -v python3 >/dev/null 2>&1; then
  python3 -c 'import ast, pathlib, sys
files = sorted(pathlib.Path("android/tools").glob("*.py"))
if not files:
    print("No android/tools/*.py files found", file=sys.stderr)
    sys.exit(1)
for p in files:
    ast.parse(p.read_text(encoding="utf-8"), filename=str(p))
print(f"Parsed {len(files)} Python files in android/tools")'
else
  echo "SKIP: python3 not found"
fi

echo "FACTORY VERIFY PASS"
