#!/usr/bin/env bash
set -euo pipefail
export GH_PROMPT_DISABLED=1

fail() {
  printf '%s\n' "$*" >&2
  exit 1
}

base="${WEB_URL:-https://shima.elgansayer.com}"
base="${base%/}"
[[ "$base" == https://?* ]] || fail "Set WEB_URL to the site's HTTPS URL."

run_id="$(gh api --method POST 'repos/{owner}/{repo}/actions/workflows/deploy-web.yml/dispatches' \
  --header 'X-GitHub-Api-Version: 2026-03-10' --raw-field ref=main --jq '.workflow_run_id')"
[[ "$run_id" =~ ^[1-9][0-9]*$ ]] || fail "GitHub did not return a Website workflow run ID."
printf 'Waiting for Website workflow run %s.\n' "$run_id"
gh run watch "$run_id" --exit-status

revision="$(gh run view "$run_id" --json headSha --jq '.headSha')"
[[ "$revision" =~ ^[0-9a-f]{40}$ ]] || fail "GitHub did not return a full revision for run $run_id."

printf 'Waiting for %s to serve %s.\n' "$base" "$revision"
curl_args=(--fail --silent --show-error --proto '=https' --max-time 10)
deadline=$((SECONDS + 600))
while (( SECONDS < deadline )); do
  if published="$(curl "${curl_args[@]}" "$base/deployment.txt?revision=$revision")" &&
     [[ "$published" == "$revision" ]]; then
    curl "${curl_args[@]}" "$base/" -o /dev/null
    curl "${curl_args[@]}" "$base/dictionary/manifest.json" -o /dev/null
    printf 'Verified %s at %s.\n' "$revision" "$base"
    exit 0
  fi
  sleep 10
done

fail "Run $run_id succeeded, but $base did not serve $revision. Check the deployment service."
