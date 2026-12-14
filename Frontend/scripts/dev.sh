#!/usr/bin/env bash
# Run the frontend locally with watch (Nuxt dev server with hot reload).
# Requests to /api are proxied to the API at http://localhost:$API_PORT; start the API
# first (API/scripts/dev.sh or run.sh). Needs Node 20.19+ or 22.12+.
#
# Config: CONFIG_FILE (default: <repo>/config/local.env). Port: FRONTEND_PORT (default 3000).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a

node_version="$(node -v 2>/dev/null | sed 's/^v//')" || true
major="${node_version%%.*}"
minor="${node_version#*.}"; minor="${minor%%.*}"
if [[ -z "${major:-}" ]] || ! { [[ "$major" -ge 23 ]] || [[ "$major" -eq 22 && "$minor" -ge 12 ]] \
    || [[ "$major" -eq 20 && "$minor" -ge 19 ]]; }; then
  echo "Node 20.19+ or 22.12+ required (found: ${node_version:-none})." >&2
  exit 1
fi

cd "$here/.."
[[ -d node_modules ]] || npm ci --no-audit --no-fund

export API_URL="http://localhost:${API_PORT:-8080}"
echo "Frontend: Node ${node_version}, proxying /api to ${API_URL}"
exec npx nuxt dev --port "${FRONTEND_PORT:-3000}"
