#!/usr/bin/env bash
# Bring the API description and the frontend types up to date, in this order:
#   1. API/scripts/generate-openapi.sh   -> API/openapi.json
#   2. Frontend/scripts/generate-types.sh -> Frontend/types/api.generated.ts
# It changes a file only when the contract changed, and says which files changed.
# Exit code: 0 when done (changed or not), 1 when a step failed.
#
# Usage: ./sync-api-types.sh
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
files=(API/openapi.json Frontend/types/api.generated.ts)

fingerprint() { (cd "$root" && sha256sum "${files[@]}" 2>/dev/null || true); }

before="$(fingerprint)"
"$root/API/scripts/generate-openapi.sh"
"$root/Frontend/scripts/generate-types.sh"
after="$(fingerprint)"

if [[ "$before" == "$after" ]]; then
  echo "API types: no change."
else
  echo "API types: changed. Files to commit:"
  printf '  %s\n' "${files[@]}"
fi
