#!/usr/bin/env bash
# Runs the whole benchmark on the graph stored in Neo4j (docker compose up -d --wait, then import; see README).
# Writes bench/results/<profile>/{results.json,results.md,chart.svg} and rewrites the marked block in README.md and README.pl.md.
# Extra settings can be passed as arguments, e.g.: bash bench/run.sh --bench.pairs-per-bucket=20 --bench.repeats=3
set -euo pipefail
cd "$(dirname "$0")/.."
# spring-boot:run starts in backend/, so the repository root is passed as an absolute path.
ROOT="$(pwd -W 2>/dev/null || pwd)"

ARGS="--bench.root=$ROOT --bench.run=true --routing.preload=false --spring.main.web-application-type=none $*"
mvn -f backend -q spring-boot:run \
  -Dspring-boot.run.jvmArguments="-Xms4g -Xmx4g" \
  -Dspring-boot.run.arguments="$ARGS"
