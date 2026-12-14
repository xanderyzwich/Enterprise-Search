#!/usr/bin/env bash
# Stop the system (reverse of run.sh). Stores in "remote" mode are left alone.
#
# Usage: ./stop.sh [--config FILE] [--volumes]
#   --config FILE   configuration file (default: config/local.env, or $CONFIG_FILE)
#   --volumes       also delete the data of local stores
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
config="${CONFIG_FILE:-$root/config/local.env}"
volumes=()

while [[ $# -gt 0 ]]; do
  case "$1" in
    --config) config="${2:?--config needs a file}"; shift 2 ;;
    --volumes) volumes=(--volumes); shift ;;
    -h|--help) sed -n '2,6p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Unknown option: $1 (try --help)" >&2; exit 2 ;;
  esac
done

[[ -f "$config" ]] || { echo "Config file not found: $config" >&2; exit 1; }
export CONFIG_FILE="$(cd "$(dirname "$config")" && pwd)/$(basename "$config")"

"$root/Frontend/scripts/stop.sh"
"$root/API/scripts/stop.sh"
"$root/DataSources/Elasticsearch/stop.sh" ${volumes[@]+"${volumes[@]}"}
"$root/DataSources/Postgres/stop.sh" ${volumes[@]+"${volumes[@]}"}
