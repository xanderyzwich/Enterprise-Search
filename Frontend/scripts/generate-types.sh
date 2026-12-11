#!/usr/bin/env bash
# Rewrite Frontend/types/api.generated.ts from API/openapi.json. The file changes only when
# the spec changed. Needs Node 20.19+ or 22.12+ (loads nvm if the node on PATH is too old).
#
# Usage: Frontend/scripts/generate-types.sh
set -euo pipefail

frontend="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

node_ok() {
  local v major minor
  v="$(node -v 2>/dev/null | sed 's/^v//')" || return 1
  major="${v%%.*}"; minor="${v#*.}"; minor="${minor%%.*}"
  [[ "$major" =~ ^[0-9]+$ ]] || return 1
  [[ "$major" -ge 23 ]] || [[ "$major" -eq 22 && "$minor" -ge 12 ]] || [[ "$major" -eq 20 && "$minor" -ge 19 ]]
}

# A git hook runs without the login shell, so nvm may not be loaded.
if ! node_ok && [[ -s "${NVM_DIR:-$HOME/.nvm}/nvm.sh" ]]; then
  # shellcheck disable=SC1091
  source "${NVM_DIR:-$HOME/.nvm}/nvm.sh" >/dev/null 2>&1 || true
  nvm use 22 >/dev/null 2>&1 || true
fi
node_ok || { echo "Frontend: Node 20.19+ or 22.12+ required (found: $(node -v 2>/dev/null || echo none))." >&2; exit 1; }

cd "$frontend"
[[ -d node_modules/openapi-typescript ]] || npm ci --no-audit --no-fund
echo "Frontend: writing types/api.generated.ts"
npm run --silent api:types
