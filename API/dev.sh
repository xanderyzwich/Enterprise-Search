#!/usr/bin/env bash
# Run the API locally with watch.
#
# Spring Boot DevTools restarts the app when compiled classes change, and a small loop
# recompiles when a source file changes. The data stores are whatever the config file
# says (local containers or remote); this script does not start them.
#
# Usage: API/dev.sh [--no-watch]
#   --no-watch   do not recompile on source changes (let your IDE build instead)
# Config: CONFIG_FILE (default: <repo>/config/local.env). Needs JDK 21 or newer.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONFIG_FILE="${CONFIG_FILE:-$here/../config/local.env}"
watch=1
[[ "${1:-}" == "--no-watch" ]] && watch=0

set -a
# shellcheck disable=SC1090
source "$CONFIG_FILE"
set +a
export SERVER_PORT="${API_PORT:-8080}"
export MANAGEMENT_SERVER_PORT="${API_MANAGEMENT_PORT:-8081}"

# Find a JDK 21+ without changing the default JDK: JAVA_HOME, then PATH, then common
# install locations.
java_major() { "$1" -version 2>&1 | sed -n '1s/.*version "\([0-9]*\).*/\1/p'; }
find_java() {
  local candidate major
  for candidate in "${JAVA_HOME:+$JAVA_HOME/bin/java}" "$(command -v java || true)" \
      "$HOME"/.jdks/*/bin/java /usr/lib/jvm/*/bin/java; do
    [[ -n "$candidate" && -x "$candidate" ]] || continue
    major="$(java_major "$candidate")"
    if [[ "$major" =~ ^[0-9]+$ && "$major" -ge 21 ]]; then
      echo "$candidate"
      return 0
    fi
  done
  return 1
}
if ! java_bin="$(find_java)"; then
  echo "JDK 21 or newer not found. Set JAVA_HOME to one." >&2
  exit 1
fi
export JAVA_HOME
JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$java_bin")")")"
export PATH="$JAVA_HOME/bin:$PATH"
echo "API: using Java $(java_major "$java_bin") at $JAVA_HOME"
echo "API: Postgres ${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}, Elasticsearch ${ELASTICSEARCH_URI}"

cd "$here"

if [[ "$watch" == 1 ]]; then
  stamp="$(mktemp)"
  (
    while sleep 2; do
      if [[ -n "$(find src pom.xml -type f -newer "$stamp" -print -quit)" ]]; then
        touch "$stamp"
        echo "[watch] change detected, compiling"
        ./mvnw -q -B compile || echo "[watch] compile failed, waiting for the next change"
      fi
    done
  ) &
  watcher=$!
  trap 'kill "$watcher" 2>/dev/null || true; rm -f "$stamp"' EXIT
fi

./mvnw -B spring-boot:run
