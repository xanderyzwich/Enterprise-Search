#!/usr/bin/env bash
# Build the API image and run it as a container, waiting until it is healthy.
# Stores in local mode are reached over the Docker network by service name; stores in
# remote mode are reached at the host and URI named in the config file.
# The data stores must already be running (or remote); see run.sh.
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

if [[ "${POSTGRES_MODE:-local}" == "local" ]]; then
  export API_POSTGRES_HOST=postgres API_POSTGRES_PORT=5432
else
  export API_POSTGRES_HOST="$POSTGRES_HOST" API_POSTGRES_PORT="$POSTGRES_PORT"
fi
if [[ "${ELASTICSEARCH_MODE:-local}" == "local" ]]; then
  export API_ELASTICSEARCH_URI=http://elasticsearch:9200
else
  export API_ELASTICSEARCH_URI="$ELASTICSEARCH_URI"
fi

echo "API: starting container on port ${API_PORT:-8080}"
echo "API: Postgres ${API_POSTGRES_HOST}:${API_POSTGRES_PORT}/${POSTGRES_DB}, Elasticsearch ${API_ELASTICSEARCH_URI}"
docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/../compose.yaml" up -d --build --wait api
