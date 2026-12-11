#!/usr/bin/env bash
# Set up the local Postgres with the catalog in one command:
#   1. start the container, 2. create the schema, 3. load the seed data.
# It shows what is happening: a spinner for each slow step and a progress bar for the load.
# Remote mode: does nothing (use migrate.sh and load.sh yourself).
#
# Usage: DataSources/Postgres/setup.sh [--reload]
#   --reload   load the catalog again even if SKUs are already there
# Config: CONFIG_FILE (default: <repo>/config/local.env).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../../config/local.env}"
export CONFIG_FILE
reload=0
[[ "${1:-}" == "--reload" ]] && reload=1
# shellcheck disable=SC1091
source "$here/../progress.sh"

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a

if [[ "${POSTGRES_MODE:-local}" == "remote" ]]; then
  echo "Postgres: remote mode (${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}), nothing to set up."
  echo "          Use DataSources/Postgres/migrate.sh and load.sh for a remote database."
  exit 0
fi

echo "Postgres: setting up the local database (3 steps)"

# Say what failed, as the last thing the user reads (the failed step's output is above it).
step="starting the container"
trap 'rc=$?; if (( rc != 0 )); then echo; echo "Postgres: setup FAILED while ${step}. The output of that step is above."; echo "          Fix the problem and run DataSources/Postgres/setup.sh again."; fi' EXIT

# ---- 1. Container
progress_run "[1/3] Starting Postgres" "$here/start.sh"
progress_ok "[1/3] Postgres is running" "(port ${POSTGRES_PORT})"

# ---- 2. Schema
step="creating the schema"
hint=""
if ! docker image inspect flyway/flyway:12.11.0 >/dev/null 2>&1; then
  hint=" (first run: downloading the migration tool)"
fi
progress_run "[2/3] Creating the schema${hint}" "$here/migrate.sh"
if grep -q 'No migration necessary' "$PROGRESS_LOG"; then
  detail="schema was already up to date"
else
  detail="$(grep -oE 'now at version v[0-9]+' "$PROGRESS_LOG" | tail -1 | sed 's/now at version /schema is at version /')"
fi
progress_ok "[2/3] Schema is ready" "$detail"

# ---- 3. Data
step="loading the catalog"
load_args=(--if-empty)
(( reload )) && load_args=()
total="$(grep -c '^\\echo LOAD ' "$here/seed/load.sql")"
load_log="$(mktemp)"
"$here/load.sh" "${load_args[@]}" >"$load_log" 2>&1 &
load_pid=$!
start=$SECONDS
seen=0
frames='|/-\'
tick=0
while kill -0 "$load_pid" 2>/dev/null; do
  started="$(grep -c '^LOAD ' "$load_log" || true)"
  current="$(grep '^LOAD ' "$load_log" | tail -1 | cut -d' ' -f2 || true)"
  finished=$(( started > 0 ? started - 1 : 0 ))   # the table named last is still loading
  if (( PROGRESS_TTY )); then
    printf '\r\033[K  %s [3/3] Loading the catalog %s (%ds)' "${frames:$((tick % 4)):1}" \
      "$(progress_bar "$finished" "$total" "${current:+loading $current}")" $((SECONDS - start))
  elif (( started > seen )); then
    echo "  ... [3/3] loading ${current}"
  fi
  seen=$started
  tick=$((tick + 1))
  sleep 0.2
done
rc=0
wait "$load_pid" || rc=$?
(( PROGRESS_TTY )) && printf '\r\033[K'
PROGRESS_SECONDS=$((SECONDS - start))
if (( rc != 0 )); then
  echo "  [failed] [3/3] Loading the catalog (${PROGRESS_SECONDS}s). Output of the command:"
  tail -n 40 "$load_log" | sed 's/^/    | /'
  exit "$rc"
fi
if grep -q 'already loaded' "$load_log"; then
  loaded="$(grep -oE '[0-9]+ SKUs' "$load_log" | head -1 | sed -E ':a;s/([0-9])([0-9]{3})( |$)/\1,\2\3/;ta')"
  progress_ok "[3/3] Catalog is already loaded" "(${loaded}), use --reload to load it again"
else
  # The last query of load.sql prints a table of counts.
  counts="$(awk -F'|' '
    function group(n,   s) { s = n; while (s ~ /[0-9][0-9][0-9][0-9]/) sub(/[0-9][0-9][0-9]($|,)/, ",&", s); return s }
    /^ (skus|fitment rows|vehicles|brands) / { name = $1; gsub(/^ +| +$/, "", name); n = $2; gsub(/ /, "", n)
      out = out (out ? ", " : "") group(n) " " name }
    END { print out }' "$load_log")"
  progress_ok "[3/3] Catalog is loaded" "$counts"
fi
rm -f "$load_log"
echo "Postgres: ready"
