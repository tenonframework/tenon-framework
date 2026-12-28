#!/usr/bin/env bash
# Three-way interleaved benchmark: Tenon/Tomcat, Tenon/Undertow, Spring Boot 4.
# Usage: ./run-3way.sh [duration_seconds] [warmup_seconds]
set -euo pipefail

BENCH_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$BENCH_DIR"
DURATION="${1:-6}"
WARMUP="${2:-2}"
PORT=18080
mkdir -p results

run_stack() {
  local mode="$1" label="$2" scenario="${3:-gradient}"
  if [ "$scenario" = "endpoints" ]; then
    ./run.sh "$mode" "$PORT" "$DURATION" "$WARMUP" endpoints \
      | tee "results/endpoints-${label}.txt"
  else
    ./run.sh "$mode" "$PORT" "$DURATION" "$WARMUP" \
      | tee "results/${label}-round${round}.txt"
  fi
}

for round in 1 2 3; do
  echo "########## ROUND $round ##########"
  run_stack tomcat tomcat
  sleep 2
  run_stack fixed undertow
  sleep 2
  run_stack springboot4 springboot4
  sleep 2
done

echo "########## ENDPOINTS ##########"
run_stack tomcat tomcat endpoints
run_stack fixed undertow endpoints
run_stack springboot4 springboot4 endpoints
