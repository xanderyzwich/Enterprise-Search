#!/usr/bin/env bash
# Apply the database migrations in DataSources/Postgres/migrations with Flyway.
# Local mode: starts the Postgres container first if it is not running.
# Remote mode: migrates the database at POSTGRES_HOST:POSTGRES_PORT.
# The account is POSTGRES_MIGRATE_USER (default: POSTGRES_USER).
# Config: CONFIG_FILE (default: <repo>/config/local.env).
set -euo pipefail

export COMPOSE_IGNORE_ORPHANS=true

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a

export MIGRATE_USER="${POSTGRES_MIGRATE_USER:-$POSTGRES_USER}"
export MIGRATE_PASSWORD="${POSTGRES_MIGRATE_PASSWORD:-$POSTGRES_PASSWORD}"

if [[ "${POSTGRES_MODE:-local}" == "remote" ]]; then
  # Reached from the Flyway container at the host in the config file.
  export MIGRATE_HOST="$POSTGRES_HOST" MIGRATE_PORT="$POSTGRES_PORT"
  echo "Postgres: migrating remote database ${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB} as ${MIGRATE_USER}"
else
  "$here/start.sh"
  # Reached from the Flyway container by the Compose service name.
  export MIGRATE_HOST=postgres MIGRATE_PORT=5432
  echo "Postgres: migrating local database as ${MIGRATE_USER}"
fi

docker compose --project-name enterprise-search --env-file "$CONFIG_FILE" \
  -f "$here/compose.yaml" run --rm -T migrate
