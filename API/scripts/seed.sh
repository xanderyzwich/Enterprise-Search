#!/usr/bin/env bash
# Generate the synthetic catalog as CSV files. The same seed and count always give the
# same files. The files are the input of DataSources/Postgres/load.sh.
#
# Usage: API/scripts/seed.sh [--seed N] [--count N] [--out DIRECTORY]
#   defaults: --seed 42 --count 50000 --out DataSources/Postgres/seed
#   --plain   write .csv files instead of .csv.gz (to read them)
# Needs JDK 21 or newer. No database or container is needed.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck disable=SC1091
source "$here/jdk.sh"
use_jdk

seed=42
count=50000
gzip=--gzip
out="$here/../../DataSources/Postgres/seed"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --seed) seed="${2:?--seed needs a number}"; shift 2 ;;
    --count) count="${2:?--count needs a number}"; shift 2 ;;
    --out) out="${2:?--out needs a directory}"; shift 2 ;;
    --plain) gzip=; shift ;;
    -h|--help) sed -n '2,9p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Unknown option: $1 (try --help)" >&2; exit 2 ;;
  esac
done

cd "$here/.."
./mvnw -q -B compile
java -cp target/classes com.example.partsearch.seed.SeedGenerator --seed "$seed" --count "$count" --out "$out" $gzip
