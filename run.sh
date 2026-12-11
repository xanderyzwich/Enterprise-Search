#!/usr/bin/env bash
# Start the system. Each data store is started only if its mode is "local";
# a store in "remote" mode is skipped (the config file says where it lives).
#
# Usage: ./run.sh [--config FILE]
#   --config FILE   configuration file (default: config/local.env, or $CONFIG_FILE)
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
config="${CONFIG_FILE:-$root/config/local.env}"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --config) config="${2:?--config needs a file}"; shift 2 ;;
    -h|--help) sed -n '2,6p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Unknown option: $1 (try --help)" >&2; exit 2 ;;
  esac
done

[[ -f "$config" ]] || { echo "Config file not found: $config" >&2; exit 1; }
export CONFIG_FILE="$(cd "$(dirname "$config")" && pwd)/$(basename "$config")"
echo "Config: $CONFIG_FILE"

"$root/DataSources/Postgres/start.sh"
"$root/DataSources/Elasticsearch/start.sh"
