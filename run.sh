#!/usr/bin/env bash
# Start the system. Each data store is started only if its mode is "local";
# a store in "remote" mode is skipped (the config file says where it lives).
#
# Usage: ./run.sh [--dev] [--config FILE]
#   --dev           start only the data stores; run the apps yourself with watch
#   --config FILE   configuration file (default: config/local.env, or $CONFIG_FILE)
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
config="${CONFIG_FILE:-$root/config/local.env}"
dev=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dev) dev=1; shift ;;
    --config) config="${2:?--config needs a file}"; shift 2 ;;
    -h|--help) sed -n '2,7p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Unknown option: $1 (try --help)" >&2; exit 2 ;;
  esac
done

[[ -f "$config" ]] || { echo "Config file not found: $config" >&2; exit 1; }
export CONFIG_FILE="$(cd "$(dirname "$config")" && pwd)/$(basename "$config")"
echo "Config: $CONFIG_FILE"

# Starts Postgres, creates the schema and loads the catalog (a remote database is left alone).
"$root/DataSources/Postgres/setup.sh" || {
  echo "run.sh: stopped, because the Postgres setup failed. Nothing else was started." >&2
  exit 1
}
"$root/DataSources/Elasticsearch/start.sh"

if [[ "$dev" == 1 ]]; then
  echo
  echo "Data stores ready. Run the apps with watch, each in its own terminal:"
  echo "  CONFIG_FILE=$CONFIG_FILE API/scripts/dev.sh"
  echo "  CONFIG_FILE=$CONFIG_FILE Frontend/scripts/dev.sh"
  exit 0
fi

"$root/API/scripts/start.sh"
"$root/Frontend/scripts/start.sh"
