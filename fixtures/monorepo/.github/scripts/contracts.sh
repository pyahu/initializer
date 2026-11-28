#!/usr/bin/env bash
# Fails when a vertical's contract breaks what the base of the change offered (monorepo guide, step 4): oasdiff for
# an OpenAPI contract, buf breaking for a Protobuf one, which must also pass buf lint and buf format (Protobuf
# contracts guide, steps 2 and 7). The base is the pull request's base, or the previous commit on main. A contract
# that is new has nothing to break; one that is gone breaks every consumer. A breaking change that is meant, such as
# the last of three pull requests that removes something, passes with the breaking-change label on its pull request
# (ALLOW_BREAKING=true) or, on main, with a "Breaking-Change: <reason>" trailer in the commit message.
set -euo pipefail
# Without a base commit it runs buf lint and buf format only.
base=${1:-}
: "${OASDIFF_IMAGE:?}" "${BUF_IMAGE:?}"
work=$(mktemp -d)
tmp=$work
trap 'rm -rf "$tmp"' EXIT
buf() { docker run --rm -v "$work:/base:ro" -v "$PWD:/head:ro" -w /head "$BUF_IMAGE" "$@"; }
# Lint and format hold for every Protobuf contract, new or not, and no label approves a failure.
for module in $( (ls -d verticals/*/api/buf.yaml 2> /dev/null || true) | xargs -r -n 1 dirname); do
  echo "$module: buf lint and buf format"
  buf lint "$module"
  buf format -d --exit-code "$module"
done
if [ -z "$base" ]; then
  echo "No base commit: nothing to compare with."
  exit 0
fi
# The repository may hold the platform in a subfolder; contracts are compared at the same path.
prefix=$(git rev-parse --show-prefix)
if ! git cat-file -e "$base:${prefix}verticals" 2> /dev/null; then
  echo "No verticals at $base: nothing to compare with."
  exit 0
fi
git -C "$(git rev-parse --show-toplevel)" archive "$base" "${prefix}verticals" | tar -x -C "$work"
work="$work/$prefix"
failed=0
# A side with no contract of a kind lists nothing; that is no failure.
protos=$( { ls -d verticals/*/api/buf.yaml || true; (cd "$work" && ls -d verticals/*/api/buf.yaml) || true; } \
  2> /dev/null | xargs -r -n 1 dirname | sort -u)
for module in $protos; do
  if [ ! -f "$work/$module/buf.yaml" ]; then
    echo "$module: new, nothing to break"
    continue
  fi
  if [ ! -f "$module/buf.yaml" ]; then
    echo "$module: removed, which breaks every consumer"
    failed=1
    continue
  fi
  echo "$module: compared with $base"
  buf breaking "$module" --against "/base/$module" || failed=1
done
contracts=$( { ls verticals/*/api/src/main/openapi/*.yaml || true
  (cd "$work" && ls verticals/*/api/src/main/openapi/*.yaml) || true; } 2> /dev/null | sort -u)
for contract in $contracts; do
  if [ ! -f "$work/$contract" ]; then
    echo "$contract: new, nothing to break"
    continue
  fi
  if [ ! -f "$contract" ]; then
    echo "$contract: removed, which breaks every consumer"
    failed=1
    continue
  fi
  echo "$contract: compared with $base"
  docker run --rm -v "$work:/base:ro" -v "$PWD:/head:ro" "$OASDIFF_IMAGE" \
    breaking "/base/$contract" "/head/$contract" --fail-on ERR || failed=1
done
if [ "$failed" -ne 0 ]; then
  if [ "${ALLOW_BREAKING:-false}" = true ] || git log -1 --format=%B | grep -q '^Breaking-Change:'; then
    echo "A breaking change, approved on purpose."
    exit 0
  fi
fi
exit "$failed"
