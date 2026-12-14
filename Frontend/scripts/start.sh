#!/usr/bin/env bash
# Build the frontend image and run it (nginx) as a container, waiting until it is healthy.
# /api is forwarded to the API container by service name. The API must already be
# running; see run.sh.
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

echo "Frontend: starting container on port ${FRONTEND_PORT:-3000} (API at http://api:8080)"
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/../compose.yaml" up -d --build --wait frontend
