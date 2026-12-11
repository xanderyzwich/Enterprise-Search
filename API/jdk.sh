# Shared by dev.sh and seed.sh. Source this file, then call use_jdk.
# Finds a JDK 21+ without changing the default JDK: JAVA_HOME, then PATH, then common
# install locations. Sets JAVA_HOME and PATH for the calling script.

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

use_jdk() {
  local java_bin
  if ! java_bin="$(find_java)"; then
    echo "JDK 21 or newer not found. Set JAVA_HOME to one." >&2
    exit 1
  fi
  export JAVA_HOME
  JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$java_bin")")")"
  export PATH="$JAVA_HOME/bin:$PATH"
  echo "API: using Java $(java_major "$java_bin") at $JAVA_HOME"
}
