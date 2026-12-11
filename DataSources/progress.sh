# Helpers that show progress while a slow command runs. Source this file.
#
# On a terminal: a spinner with the elapsed time, and a progress bar.
# Otherwise (CI, a log file): plain lines with no control characters.
#
#   progress_run "message" command [args...]   run a command with a spinner; on failure show its output
#   progress_ok "message" ["detail"]           print a finished line, with the time of the last progress_run
#   progress_bar CURRENT TOTAL "label"         print a bar such as [######------] 3/6 label

if [[ -t 1 ]]; then PROGRESS_TTY=1; else PROGRESS_TTY=0; fi
PROGRESS_LOG=""
PROGRESS_SECONDS=0
_progress_frames='|/-\'

progress_run() {
  local message="$1"; shift
  local start=$SECONDS rc=0 pid i=0
  PROGRESS_LOG="$(mktemp)"
  if (( PROGRESS_TTY )); then
    "$@" >"$PROGRESS_LOG" 2>&1 &
    pid=$!
    while kill -0 "$pid" 2>/dev/null; do
      printf '\r\033[K  %s %s (%ds)' "${_progress_frames:$((i % 4)):1}" "$message" $((SECONDS - start))
      i=$((i + 1))
      sleep 0.2
    done
    wait "$pid" || rc=$?
    printf '\r\033[K'
  else
    echo "  ... $message"
    "$@" >"$PROGRESS_LOG" 2>&1 || rc=$?
  fi
  PROGRESS_SECONDS=$((SECONDS - start))
  if (( rc != 0 )); then
    echo "  [failed] $message (${PROGRESS_SECONDS}s). Output of the command:"
    tail -n 40 "$PROGRESS_LOG" | sed 's/^/    | /'
    return "$rc"
  fi
}

progress_ok() {
  echo "  [ok] $1 (${PROGRESS_SECONDS}s)${2:+  $2}"
}

progress_bar() {
  local current=$1 total=$2 label=$3 width=24 filled bar='' i
  filled=$((current * width / total))
  for ((i = 0; i < width; i++)); do
    if ((i < filled)); then bar+='#'; else bar+='-'; fi
  done
  printf '[%s] %d/%d %s' "$bar" "$current" "$total" "$label"
}
