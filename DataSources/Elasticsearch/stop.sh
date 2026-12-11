#!/usr/bin/env bash
# Stop the local Elasticsearch container. Data is kept unless --volumes is given.
# Does nothing when ELASTICSEARCH_MODE=remote.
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

if [[ "${ELASTICSEARCH_MODE:-local}" == "remote" ]]; then
  echo "Elasticsearch: remote mode, nothing to stop"
  exit 0
fi

args=()
if [[ "${1:-}" == "--volumes" ]]; then
  args+=(--volumes)
  echo "Elasticsearch: stopping and deleting the data volume"
else
  echo "Elasticsearch: stopping (data volume kept)"
fi
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/compose.yaml" down ${args[@]+"${args[@]}"}
