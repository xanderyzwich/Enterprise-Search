#!/usr/bin/env bash
# Run every test of the project, cheapest first, and stop at the first failure:
#   1. Frontend: lint, type check, unit tests
#   2. API: all tests (Testcontainers starts its own Postgres and Elasticsearch, so Docker must run)
#   3. Browser tests: starts the system with ./run.sh, runs Playwright against it, stops it again
# A system that was already running is used and left running.
#
# Usage: ./test-all.sh [--skip-api] [--skip-e2e] [--keep-running]
#   --skip-api      skip step 2 (it takes about four minutes)
#   --skip-e2e      skip step 3
#   --keep-running  leave the system running after the browser tests
#
# Needs: Docker, JDK 21 (found like API/scripts/dev.sh does), Node with `npm ci` done in Frontend/,
# and a Chromium for step 3 (see find_chromium below).
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
skip_api=0
skip_e2e=0
keep_running=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --skip-api) skip_api=1; shift ;;
    --skip-e2e) skip_e2e=1; shift ;;
    --keep-running) keep_running=1; shift ;;
    -h|--help) sed -n '2,14p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Unknown option: $1 (try --help)" >&2; exit 2 ;;
  esac
done

results=()
started_system=0
failed=""

# The shopper-facing address. A reply here means the system is up.
base_url="${E2E_BASE_URL:-http://localhost:3000}"
system_is_up() { curl -fs -o /dev/null --max-time 5 "$base_url/api/search?pageSize=1"; }

# Runs one step. The result goes into the summary; the first failure stops the script.
step() {
  local name="$1"; shift
  local started=$SECONDS
  echo
  echo "=== $name"
  if "$@"; then
    results+=("PASS  $name ($((SECONDS - started)) s)")
  else
    results+=("FAIL  $name ($((SECONDS - started)) s)")
    failed="$name"
    return 1
  fi
}

summary() {
  local code=$?
  if [[ "$started_system" == 1 && "$keep_running" == 0 ]]; then
    echo
    echo "=== Stopping the system"
    "$root/stop.sh" > /dev/null 2>&1 || echo "stop.sh failed: stop the containers yourself" >&2
  fi
  echo
  echo "=== Summary"
  printf '%s\n' ${results[@]+"${results[@]}"}
  [[ "$skip_api" == 1 ]] && echo "SKIP  API tests"
  [[ "$skip_e2e" == 1 ]] && echo "SKIP  Browser tests"
  if [[ -n "$failed" ]]; then
    echo "Stopped at: $failed"
  elif [[ "$code" == 0 ]]; then
    echo "All tests passed."
  fi
  exit "$code"
}
trap summary EXIT

frontend_checks() {
  [[ -d "$root/Frontend/node_modules" ]] || { echo "Run 'npm ci' in Frontend/ first." >&2; return 1; }
  (cd "$root/Frontend" && npm run lint && npm run typecheck && npm test)
}

api_tests() {
  # shellcheck source=API/scripts/jdk.sh
  source "$root/API/scripts/jdk.sh"
  use_jdk
  (cd "$root/API" && ./mvnw --batch-mode test)
}

# Playwright's own Chromium when it is installed. Otherwise any Chromium that is already on this
# machine (another Playwright build, or a system browser). Nothing is downloaded.
find_chromium() {
  if [[ -n "${E2E_CHROMIUM:-}" ]]; then echo "$E2E_CHROMIUM"; return 0; fi
  local own
  own="$(cd "$root/Frontend" && node -e "console.log(require('@playwright/test').chromium.executablePath())" 2>/dev/null || true)"
  if [[ -n "$own" && -x "$own" ]]; then return 0; fi
  local candidate
  for candidate in $(ls -d "$HOME"/.cache/ms-playwright/chromium-*/chrome-linux*/chrome 2>/dev/null | sort -r) \
      "$(command -v chromium || true)" "$(command -v chromium-browser || true)" "$(command -v google-chrome || true)"; do
    if [[ -n "$candidate" && -x "$candidate" ]]; then echo "$candidate"; return 0; fi
  done
  return 1
}

browser_tests() {
  local chromium
  if ! chromium="$(find_chromium)"; then
    echo "No Chromium found. Run 'npx playwright install chromium' in Frontend/, or set E2E_CHROMIUM." >&2
    return 1
  fi
  if system_is_up; then
    echo "The system is already running at $base_url. It is used as it is, and left running."
  else
    echo "Starting the system (./run.sh)"
    started_system=1
    "$root/run.sh" || return 1
  fi
  if [[ -n "$chromium" ]]; then
    echo "Chromium: $chromium"
    (cd "$root/Frontend" && E2E_CHROMIUM="$chromium" npm run e2e)
  else
    (cd "$root/Frontend" && npm run e2e)
  fi
}

step "Frontend: lint, type check, unit tests" frontend_checks
[[ "$skip_api" == 1 ]] || step "API tests" api_tests
[[ "$skip_e2e" == 1 ]] || step "Browser tests" browser_tests
