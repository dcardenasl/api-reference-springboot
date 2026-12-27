#!/bin/sh
# Assertions for SB-20: workflow triggers, Release creation from the CHANGELOG, README public links.
# Usage: sh .github/scripts/check-publish.sh   (run from the repository root)
set -eu

Q=.github/workflows/quality.yml
R=.github/workflows/release.yml
fail() { echo "check-publish: FAIL: $1" >&2; exit 1; }
has() { grep -Eq -- "$1" "$2" || fail "$3"; }

# C1: quality.yml triggers (pull requests to main, manual) and the full gate.
has '^  pull_request:' "$Q" "quality.yml: missing pull_request trigger"
has '^    branches: \[main\]' "$Q" "quality.yml: pull_request is not limited to main"
has '^  workflow_dispatch:' "$Q" "quality.yml: missing workflow_dispatch"
has 'sh scripts/check\.sh verify' "$Q" "quality.yml: does not run the full gate"

# C1: release.yml triggers (v* tags, manual with a required tag input).
has '^  push:' "$R" "release.yml: missing push trigger"
has 'tags: \["v\*"\]' "$R" "release.yml: missing v* tag trigger"
has '^  workflow_dispatch:' "$R" "release.yml: missing workflow_dispatch"
has '^    inputs:' "$R" "release.yml: workflow_dispatch has no inputs"
has '^      tag:' "$R" "release.yml: missing tag input"
has '^        required: true' "$R" "release.yml: tag input is not required"
has 'contents: write' "$R" "release.yml: needs contents: write to publish"

# C1: the Release is built from the CHANGELOG.
has 'CHANGELOG\.md > notes\.md' "$R" "release.yml: notes are not extracted from CHANGELOG.md"
has 'gh release create .*--notes-file notes\.md' "$R" "release.yml: does not create the Release with the CHANGELOG notes"

# C2: README links to the public spec repository, no relative or placeholder URL.
README=README.md
URL=https://github.com/dcardenasl/api-reference-spec
n=$(grep -c "]($URL" "$README" || true)
[ "$n" -ge 1 ] || fail "README.md: no link to $URL"
# every markdown link target is absolute https, an anchor, or a file that exists inside this repository
# (never a ../ path, which is how the spec repository used to be referenced)
for target in $(grep -oE '\]\([^) ]*\)' "$README" | sed -e 's/^](//' -e 's/)$//'); do
  case "$target" in
    https://*|\#*) ;;
    ../*|/*|http://*) fail "README.md: relative-outside-repo or non-https link: $target" ;;
    *) [ -e "${target%%#*}" ] || fail "README.md: local link to a missing file: $target" ;;
  esac
done
# no link may point at the spec repo through anything other than the public URL
if grep -En '\]\([^)]*api-reference-spec' "$README" | grep -v "]($URL" >/dev/null; then
  fail "README.md: a link to api-reference-spec does not use $URL"
fi
if grep -Eni 'your-org|your-user|<owner>|<org>|example\.com/|TODO|placeholder|\]\(\.\.?/' "$README" | grep -v 'admin@example.com' >/dev/null; then
  fail "README.md: placeholder or relative URL found"
fi

echo "check-publish: OK"
