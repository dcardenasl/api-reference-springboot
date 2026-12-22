#!/usr/bin/env bash
# Instala o sincroniza los hooks gestionados por DCL en .git/hooks.
# Idempotente. No pisa hooks propios: si existe uno sin marca dcl-managed-hook, lo respalda como <hook>.local.
set -euo pipefail

root="$(git rev-parse --show-toplevel)"
src="${1:-$root/.dcl/hooks}"
dst="$(git rev-parse --git-path hooks)"
mkdir -p "$dst"

for h in commit-msg pre-push pre-commit; do
  [ -f "$src/$h" ] || continue
  if [ -f "$dst/$h" ] && ! grep -q 'dcl-managed-hook' "$dst/$h"; then
    mv "$dst/$h" "$dst/$h.local"
    echo "respaldado hook propio: $h.local"
  fi
  cp "$src/$h" "$dst/$h"
  chmod +x "$dst/$h"
  echo "instalado: $h"
done
