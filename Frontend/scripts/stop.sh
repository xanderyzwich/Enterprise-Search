#!/usr/bin/env bash
# Stop the frontend container.
# Config: CONFIG_FILE (default: <repo>/config/local.env).
set -euo pipefail

# One compose project, one compose file per component: ignore the "orphan" warning.
export COMPOSE_IGNORE_ORPHANS=true

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"

echo "Frontend: stopping"
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/../compose.yaml" down
