#!/usr/bin/env bash
# Start the local Elasticsearch container and wait until it is healthy.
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
  echo "Elasticsearch: remote mode, nothing to start (${ELASTICSEARCH_URI})"
  exit 0
fi

# The container's published port comes from the URI, so there is one source of truth.
port="${ELASTICSEARCH_URI##*:}"
port="${port%%/*}"
export ELASTICSEARCH_PORT="$port"

echo "Elasticsearch: starting local container on port ${ELASTICSEARCH_PORT}"
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/compose.yaml" up -d --wait elasticsearch
