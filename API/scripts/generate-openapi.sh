#!/usr/bin/env bash
# Rewrite API/openapi.json from the controllers. The file changes only when the API
# contract changed. Needs JDK 21+ (found like dev.sh does). No database or Elasticsearch.
#
# Usage: API/scripts/generate-openapi.sh
set -euo pipefail

api="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck disable=SC1091
source "$api/scripts/jdk.sh"
use_jdk

cd "$api"
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
echo "API: writing openapi.json"
# -Dopenapi.write=true makes the spec test write the file instead of comparing it.
if ! ./mvnw -q -B test -Dtest='OpenApiSpecTests#theCheckedInSpecMatchesTheControllers' \
    -Dsurefire.failIfNoSpecifiedTests=true -Dopenapi.write=true >"$log" 2>&1; then
  cat "$log" >&2
  echo "API: the OpenAPI description could not be built (see the output above)." >&2
  exit 1
fi
