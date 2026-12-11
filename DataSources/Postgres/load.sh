#!/usr/bin/env bash
# Load the seed data in DataSources/Postgres/seed into Postgres. The load replaces all
# catalog data. The schema must exist: run migrate.sh first.
# Local mode: starts the Postgres container first if it is not running.
# Remote mode: loads into the database at POSTGRES_HOST:POSTGRES_PORT.
#
# Usage: DataSources/Postgres/load.sh [--if-empty]
#   --if-empty   do nothing when the sku table already has rows
# Config: CONFIG_FILE (default: <repo>/config/local.env).
set -euo pipefail

export COMPOSE_IGNORE_ORPHANS=true

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"
if_empty=0
[[ "${1:-}" == "--if-empty" ]] && if_empty=1

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a

export MIGRATE_USER="${POSTGRES_MIGRATE_USER:-$POSTGRES_USER}"
export MIGRATE_PASSWORD="${POSTGRES_MIGRATE_PASSWORD:-$POSTGRES_PASSWORD}"

if [[ "${POSTGRES_MODE:-local}" == "remote" ]]; then
  export MIGRATE_HOST="$POSTGRES_HOST" MIGRATE_PORT="$POSTGRES_PORT"
else
  "$here/start.sh"
  export MIGRATE_HOST=postgres MIGRATE_PORT=5432
fi

compose=(docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" -f "$here/compose.yaml")

if [[ "$if_empty" == 1 ]]; then
  rows="$("${compose[@]}" run --rm -T --entrypoint psql seed -Atc "select count(*) from sku" | tr -d '[:space:]')"
  if [[ "$rows" != "0" ]]; then
    echo "Postgres: seed data already loaded ($rows SKUs), skipping"
    exit 0
  fi
fi

echo "Postgres: loading seed data as ${MIGRATE_USER}"
"${compose[@]}" run --rm -T seed
