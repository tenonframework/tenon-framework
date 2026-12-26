#!/usr/bin/env bash
# Real-world load test: H2/MyBatis + gRPC pricing + large JSON (Tenon vs Spring Boot 4).
# Usage: ./run.sh [tenon|springboot4|compare|verify] [duration_seconds] [warmup_seconds] [rounds]
set -euo pipefail

RW_DIR="$(cd "$(dirname "$0")" && pwd)"
BENCH_DIR="$(cd "$RW_DIR/.." && pwd)"
MODE="${1:-compare}"
DURATION="${2:-4}"
WARMUP="${3:-1}"
ROUNDS="${4:-2}"

TENON_PORT=19080
SB4_PORT=19081
BACKEND_PORT=19090

TENON_JAR="$RW_DIR/tenon-app/target/realworld-tenon-app.jar"
SB4_JAR="$RW_DIR/springboot4-app/target/realworld-springboot4-app.jar"
BACKEND_JAR="$RW_DIR/grpc-backend/target/realworld-grpc-backend.jar"
PAYLOAD="$RW_DIR/payloads/batch-orders.json"
TENON_CFG="$RW_DIR/configs/tenon/config.yml"

resolve_java() {
  if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
    printf '%s\n' "${JAVA_HOME}/bin/java"
    return
  fi
  local best
  best="$( { ls -d "$HOME"/dev/jdk*/Contents/Home/bin/java \
             /Library/Java/JavaVirtualMachines/*/Contents/Home/bin/java \
             /opt/homebrew/opt/openjdk*/bin/java 2>/dev/null || true; } \
          | sed -E 's/.*(jdk|openjdk@?)([0-9]+).*/\2\t&/' \
          | awk -F'\t' '$1 >= 17' \
          | sort -nr | head -1 | cut -f2-)"
  printf '%s\n' "${best:-$(command -v java || true)}"
}
JAVA="$(resolve_java)"
if [ -z "$JAVA" ] || [ ! -x "$JAVA" ]; then
  echo "No JDK found; set JAVA_HOME to Java 17+." >&2
  exit 1
fi

for jar in "$BACKEND_JAR" "$TENON_JAR" "$SB4_JAR"; do
  if [ ! -f "$jar" ]; then
    echo "Missing $jar. Build first: (cd bench/realworld && mvn -q package -DskipTests) && (cd springboot4-app && mvn -q package -DskipTests)" >&2
    exit 1
  fi
done
if [ ! -f "$PAYLOAD" ]; then
  python3 "$RW_DIR/gen-payload.py" "$PAYLOAD" >/dev/null
fi

TMP="$(mktemp -d)"
BACKEND_PID=""
APP_PID=""
cleanup() {
  [ -n "$APP_PID" ] && kill "$APP_PID" 2>/dev/null || true
  [ -n "$BACKEND_PID" ] && kill "$BACKEND_PID" 2>/dev/null || true
  rm -rf "$TMP"
}
trap cleanup EXIT

go build -o "$TMP/loadtest" "$BENCH_DIR/loadtest.go"

"$JAVA" -Xms512m -Xmx512m -jar "$BACKEND_JAR" "$BACKEND_PORT" > "$TMP/backend.log" 2>&1 &
BACKEND_PID=$!
for i in $(seq 1 40); do
  if grep -q "listening on" "$TMP/backend.log" 2>/dev/null; then break; fi
  sleep 0.25
done

wait_ready() {
  local port="$1" log="$2"
  for i in $(seq 1 80); do
    if curl -s --max-time 2 -o /dev/null "http://127.0.0.1:$port/api/orders/1"; then
      return 0
    fi
    if ! kill -0 "$APP_PID" 2>/dev/null; then
      echo "Application exited unexpectedly:" >&2
      tail -30 "$log" >&2
      exit 1
    fi
    sleep 0.25
  done
  echo "Application on $port did not become ready:" >&2
  tail -30 "$log" >&2
  exit 1
}

start_app() {
  local stack="$1"
  if [ "$stack" = "tenon" ]; then
    if [ ! -f "$TENON_CFG" ]; then
      cp "$RW_DIR/tenon-app/src/main/resources/config.yml" "$TENON_CFG"
    fi
    "$JAVA" -Xms1g -Xmx1g "-Dconfig.path=$TENON_CFG" -jar "$TENON_JAR" > "$TMP/tenon.log" 2>&1 &
    APP_PID=$!
    wait_ready "$TENON_PORT" "$TMP/tenon.log"
    echo "=== tenon realworld | port=$TENON_PORT ==="
  else
    "$JAVA" -Xms1g -Xmx1g -jar "$SB4_JAR" > "$TMP/sb4.log" 2>&1 &
    APP_PID=$!
    wait_ready "$SB4_PORT" "$TMP/sb4.log"
    echo "=== springboot4 realworld | port=$SB4_PORT ==="
  fi
}

stop_app() {
  local pid="$APP_PID"
  APP_PID=""
  [ -n "$pid" ] && kill "$pid" 2>/dev/null || true
  for i in $(seq 1 40); do
    if ! kill -0 "$pid" 2>/dev/null; then break; fi
    sleep 0.1
  done
  sleep 0.5
}

run_scenarios() {
  local stack="$1" port="$2"
  start_app "$stack"
  for c in 1 8 22 64; do
    echo "--- scenario=db concurrency=$c ---"
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$port/api/orders/1"
    echo "--- scenario=json concurrency=$c ---"
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$port/api/orders/page?size=50"
    echo "--- scenario=rpc concurrency=$c ---"
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$port/api/orders/quote?id=1"
    echo "--- scenario=batch concurrency=$c ---"
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -method POST -H "Content-Type: application/json" -body-file "$PAYLOAD" \
      -url "http://127.0.0.1:$port/api/orders/batch"
    echo "--- scenario=mixed concurrency=$c ---"
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$port/api/orders/mixed?size=20&rpc=4"
  done
  stop_app
}

if [ "$MODE" = "verify" ]; then
  start_app tenon
  stop_app
  start_app springboot4
  stop_app
  echo "Both stacks started cleanly."
  exit 0
fi

if [ "$MODE" = "tenon" ]; then
  run_scenarios tenon "$TENON_PORT"
  exit 0
fi

if [ "$MODE" = "springboot4" ]; then
  run_scenarios springboot4 "$SB4_PORT"
  exit 0
fi

if [ "$MODE" = "compare" ]; then
  for r in $(seq 1 "$ROUNDS"); do
    echo "########## ROUND $r ##########"
    run_scenarios tenon "$TENON_PORT"
    run_scenarios springboot4 "$SB4_PORT"
  done
  exit 0
fi

echo "Unknown mode '$MODE' (expected tenon|springboot4|compare|verify)" >&2
exit 1
