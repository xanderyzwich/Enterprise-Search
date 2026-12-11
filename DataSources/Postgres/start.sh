#!/usr/bin/env bash
# Start the local Postgres container and wait until it is healthy.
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
  echo "Postgres: remote mode, nothing to start (${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB})"
  exit 0
fi

echo "Postgres: starting local container on port ${POSTGRES_PORT}"
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/compose.yaml" up -d --wait postgres
