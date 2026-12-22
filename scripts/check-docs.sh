#!/bin/sh
# Checks the public documents. Usage: sh scripts/check-docs.sh readme|license|community|adr
set -eu
cd "$(dirname "$0")/.."
has() { grep -qiF -- "$2" "$1" || { echo "$1 lacks: $2" >&2; exit 1; }; }
case "${1:-}" in
  readme) for t in "Java 25" "docker compose up" "scripts/check.sh" ADMIN_EMAIL ADMIN_PASSWORD JWT_SECRET DATABASE_URL \
            "conformance/run.sh" "api-reference-spec" LICENSE docs/adr; do has README.md "$t"; done ;;
  license) has LICENSE "MIT License"; has LICENSE "David Cardenas Lorca" ;;
  community) has SECURITY.md vulnerab; has SECURITY.md report; has CONTRIBUTING.md "scripts/check.sh" ;;
  adr) test "$(ls docs/adr/[0-9]*.md | wc -l)" -ge 3; for f in docs/adr/[0-9]*.md; do has "$f" Accepted; done ;;
  *) echo "usage: sh scripts/check-docs.sh readme|license|community|adr" >&2; exit 2 ;;
esac
