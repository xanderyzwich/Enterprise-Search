#!/usr/bin/env bash
# Stop the local Postgres container. Data is kept unless --volumes is given.
# Does nothing when POSTGRES_MODE=remote.
# Config: CONFIG_FILE (default: <repo>/config/local.env).
set -euo pipefail

# One compose project, one compose file per component: ignore the "orphan" warning.
export COMPOSE_IGNORE_ORPHANS=true

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a

if [[ "${POSTGRES_MODE:-local}" == "remote" ]]; then
  echo "Postgres: remote mode, nothing to stop"
  exit 0
fi

args=()
if [[ "${1:-}" == "--volumes" ]]; then
  args+=(--volumes)
  echo "Postgres: stopping and deleting the data volume"
else
  echo "Postgres: stopping (data volume kept)"
fi
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/compose.yaml" down ${args[@]+"${args[@]}"}
