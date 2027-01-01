#!/usr/bin/env bash
# Deploy the Website artifact using outbound GitHub access from the VPS.
set -euo pipefail
umask 022
export GH_PROMPT_DISABLED=1

repository=elgansayer/shima-sanpo
workflow=deploy-web.yml
artifact=shima-sanpo-website
site_root="$HOME/shima-sanpo"
releases="$site_root/releases"
release_pattern='(main|bootstrap)-([0-9a-f]{40})-[A-Za-z0-9]{8}'

fail() {
  printf '%s\n' "$*" >&2
  exit 1
}

github_api() {
  gh api --hostname github.com "$@"
}

main_revision() {
  github_api "repos/$repository/git/ref/heads/main" --jq '.object.sha'
}

mode=main
if (( $# != 0 )); then
  if [[ $# != 3 || "$1" != --bootstrap || ! "$2" =~ ^[1-9][0-9]*$ || ! "$3" =~ ^[0-9a-f]{40}$ ]]; then
    fail "Usage: pull-website.sh [--bootstrap RUN_ID PR_HEAD_SHA]"
  fi
  mode=bootstrap
  run_id="$2"
  revision="$3"
fi

mkdir -p -- "$releases"
exec 9>"$site_root/.deploy.lock"
flock --exclusive 9

active_kind=
active_revision=
if [[ -L "$site_root/current" ]]; then
  current="$(readlink -- "$site_root/current")"
  [[ "$current" =~ ^releases/$release_pattern$ ]] ||
    fail "Unexpected current release target: $current"
  active_kind="${BASH_REMATCH[1]}"
  active_revision="${BASH_REMATCH[2]}"
elif [[ -e "$site_root/current" ]]; then
  fail "The current path already exists and is not a release symlink."
fi

if [[ "$mode" == bootstrap ]]; then
  metadata="$(github_api "repos/$repository/actions/runs/$run_id" \
    --jq '[.path | split("@")[0]] + [.event, .conclusion, .head_sha] | @tsv')"
  expected="$(printf '.github/workflows/%s\tpull_request\tsuccess\t%s' "$workflow" "$revision")"
  [[ "$metadata" == "$expected" ]] ||
    fail "Run $run_id does not match the approved successful Website pull-request run."
  if [[ -n "$active_revision" ]]; then
    if [[ "$active_kind" == bootstrap && "$active_revision" == "$revision" ]]; then
      exit 0
    fi
    fail "Bootstrap is available only before the first release."
  fi
else
  revision="$(main_revision)"
  [[ "$revision" =~ ^[0-9a-f]{40}$ ]] || fail "GitHub did not return a full commit SHA for main."
  if [[ "$active_kind" == main && "$active_revision" == "$revision" ]]; then
    exit 0
  fi

  run_id="$(github_api --method GET "repos/$repository/actions/runs" \
    -f branch=main -f head_sha="$revision" -f status=success -F per_page=100 \
    --jq '[.workflow_runs[] | select((.path | split("@")[0]) == ".github/workflows/deploy-web.yml")
      | select(.event == "push" or .event == "workflow_dispatch")]
      | max_by([.created_at, .id]) | .id // empty')"
  if [[ -z "$run_id" ]]; then
    printf 'Waiting for a successful Website workflow on main at %s.\n' "$revision"
    exit 0
  fi
  [[ "$run_id" =~ ^[1-9][0-9]*$ ]] || fail "GitHub did not return a valid workflow run ID."

  if [[ "$active_kind" == main ]]; then
    relation="$(github_api "repos/$repository/compare/$active_revision...$revision" --jq '.status')"
    if [[ "$relation" != ahead ]]; then
      printf 'Preserving %s because main at %s does not descend from it.\n' "$active_revision" "$revision"
      exit 0
    fi
  fi
fi

staging="$(mktemp -d "$site_root/.incoming.XXXXXXXX")"
trap 'rm -r -- "$staging"' EXIT
mkdir -- "$staging/site"
gh run download "$run_id" --repo "github.com/$repository" --name "$artifact" --dir "$staging/site"

unexpected="$(find "$staging/site" ! -type d ! -type f -print -quit)"
[[ -z "$unexpected" ]] || fail "Website artifact contains a path that is not a regular file or directory."
for required in index.html worker.js course/ja.js assets/icon.png assets/island_day.webp \
  assets/island_night.webp assets/otter_boat.webp assets/otter_book.webp dictionary/manifest.json dictionary/ja-teaching.json \
  dictionary/packs/index.json dictionary/packs/ja-jmdict-common.jsonl.gz; do
  [[ -s "$staging/site/$required" ]] || fail "Website artifact is missing $required."
done

if [[ "$mode" == main ]]; then
  observed_tip="$(main_revision)"
  if [[ "$observed_tip" != "$revision" ]]; then
    printf 'Main moved during download. The timer will check again on its next run.\n'
    exit 0
  fi
fi

printf '%s\n' "$revision" > "$staging/site/deployment.txt"
chmod -R a+rX -- "$staging/site"
release="$mode-$revision-${staging##*.}"
mv -- "$staging/site" "$releases/$release"
ln -s -- "releases/$release" "$staging/current"
mv -Tf -- "$staging/current" "$site_root/current"

# Leave the active release and the two most recent previous releases in place.
ordered="$(find "$releases" -regextype posix-extended -mindepth 1 -maxdepth 1 -type d \
  -regex ".*/$release_pattern" -printf '%T@ %f\n' | sort -nr)"
keep=2
while read -r _ previous; do
  if [[ -z "$previous" || "$previous" == "$release" ]]; then
    continue
  fi
  if (( keep > 0 )); then
    keep=$((keep - 1))
    continue
  fi
  rm -r -- "${releases:?}/$previous"
done <<< "$ordered"

printf 'Activated %s from GitHub Actions run %s.\n' "$revision" "$run_id"
