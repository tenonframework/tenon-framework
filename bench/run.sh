#!/usr/bin/env bash
# Reproducible Tenon MVC / Spring Boot 4 load test runner.
# Usage: ./run.sh [default|fixed|tomcat|virtual|overload|springboot4|springboot4-virtual|compare] [port] [duration_seconds] [warmup_seconds] [gradient|endpoints]
set -euo pipefail

BENCH_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$BENCH_DIR/.." && pwd)"
MODE="${1:-fixed}"
PORT="${2:-18080}"
DURATION="${3:-6}"
WARMUP="${4:-2}"
SCENARIO="${5:-gradient}"

TENON_JAR="$ROOT_DIR/examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar"
SB4_JAR="$BENCH_DIR/springboot4/target/springboot4-bench.jar"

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
  echo "No JDK found; set JAVA_HOME to a Java 17+ installation." >&2
  exit 1
fi

if [ "$MODE" = "compare" ]; then
  # Same JVM, heap, load generator, payload and concurrency gradient for both stacks.
  "$BENCH_DIR/run.sh" fixed "$PORT" "$DURATION" "$WARMUP" | tee "$BENCH_DIR/results/tenon-fixed.txt"
  "$BENCH_DIR/run.sh" springboot4 "$PORT" "$DURATION" "$WARMUP" | tee "$BENCH_DIR/results/springboot4.txt"
  "$BENCH_DIR/run.sh" springboot4-virtual "$PORT" "$DURATION" "$WARMUP" | tee "$BENCH_DIR/results/springboot4-virtual.txt"
  "$BENCH_DIR/run.sh" fixed "$PORT" "$DURATION" "$WARMUP" endpoints | tee "$BENCH_DIR/results/endpoints-tenon.txt"
  "$BENCH_DIR/run.sh" springboot4 "$PORT" "$DURATION" "$WARMUP" endpoints | tee "$BENCH_DIR/results/endpoints-springboot4.txt"
  exit 0
fi

IS_SB4=false
case "$MODE" in
  springboot4|springboot4-virtual) IS_SB4=true ;;
esac

if $IS_SB4; then
  if [ ! -f "$SB4_JAR" ]; then
    echo "Missing Spring Boot 4 fat jar. Build first: (cd bench/springboot4 && mvn package -DskipTests)" >&2
    exit 1
  fi
else
  if [ ! -f "$TENON_JAR" ]; then
    echo "Missing fat jar. Build first: mvn -pl examples/example-mvc -am package -DskipTests -Dmaven.javadoc.skip=true" >&2
    exit 1
  fi
  if [ ! -f "$BENCH_DIR/configs/$MODE/config.yml" ]; then
    echo "Unknown mode '$MODE' (expected default|fixed|tomcat|virtual|overload|springboot4|springboot4-virtual|compare)" >&2
    exit 1
  fi
  if [ "$MODE" = "tomcat" ]; then
    TENON_JAR="$BENCH_DIR/target/tenon-tomcat-bench.jar"
    if [ ! -f "$TENON_JAR" ]; then
      python3 "$BENCH_DIR/build-tomcat-jar.py"
    fi
  fi
fi

TMP="$(mktemp -d)"
PID=""
cleanup() {
  if [ -n "$PID" ]; then
    kill -9 "$PID" 2>/dev/null || true
    wait "$PID" 2>/dev/null || true
  fi
  rm -rf "$TMP"
}
trap cleanup EXIT

go build -o "$TMP/loadtest" "$BENCH_DIR/loadtest.go"

if $IS_SB4; then
  export BENCH_PORT="$PORT"
  if [ "$MODE" = "springboot4-virtual" ]; then
    export BENCH_VIRTUAL=true
    echo "=== springboot4-bench | mode=$MODE (virtual threads) port=$PORT ==="
  else
    export BENCH_VIRTUAL=false
    export BENCH_TOMCAT_MAX=22
    export BENCH_TOMCAT_MIN=22
    echo "=== springboot4-bench | mode=$MODE (Tomcat 22 threads, WARN) port=$PORT ==="
  fi
  "$JAVA" -Xms1g -Xmx1g -jar "$SB4_JAR" > "$TMP/server.log" 2>&1 &
  PID=$!
else
  CFG="$BENCH_DIR/configs/$MODE/config.yml"
  if [ "$PORT" != "18080" ]; then
    mkdir -p "$TMP/conf"
    sed "s/port: 18080/port: $PORT/" "$CFG" > "$TMP/conf/config.yml"
    touch "$TMP/conf/config-bench.yml"
    CFG="$TMP/conf/config.yml"
  fi

  "$JAVA" -Xms1g -Xmx1g "-Dconfig.path=$CFG" -jar "$TENON_JAR" > "$TMP/server.log" 2>&1 &
  PID=$!
  echo "=== tenon-mvc bench | mode=$MODE port=$PORT ==="
fi
echo "JVM: $("$JAVA" -version 2>&1 | head -1)"

if ! curl -s --retry 30 --retry-connrefused --retry-delay 1 --max-time 5 \
  -o /dev/null "http://127.0.0.1:$PORT/users/1"; then
  echo "Server failed to start:" >&2
  cat "$TMP/server.log" >&2
  exit 1
fi

if [ "$MODE" = "overload" ]; then
  # Saturate 4 container worker threads with 400ms requests; backpressure is handled by the container.
  echo "=== overload case: worker-threads=4, /users/slow?ms=400 ==="
  for c in 8 16 32 64; do
    "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$PORT/users/slow?ms=400"
  done
  exit 0
fi

if [ "$SCENARIO" = "endpoints" ]; then
  echo "=== endpoints comparison (c=64) ==="
  for path in /users/meta /users/1 /users; do
    "$TMP/loadtest" -c 64 -d "$DURATION" -warmup "$WARMUP" \
      -url "http://127.0.0.1:$PORT$path"
  done
  "$TMP/loadtest" -c 64 -d "$DURATION" -warmup "$WARMUP" \
    -H "X-Auth-Token: bench" -url "http://127.0.0.1:$PORT/users/secure"
  "$TMP/loadtest" -c 64 -d "$DURATION" -warmup "$WARMUP" \
    -method POST -H "Content-Type: application/json" \
    -body '{"id":100,"name":"Bench","email":"bench@example.com"}' \
    -url "http://127.0.0.1:$PORT/users"
  exit 0
fi

for c in 1 8 22 64 128; do
  "$TMP/loadtest" -c "$c" -d "$DURATION" -warmup "$WARMUP" \
    -url "http://127.0.0.1:$PORT/users/1"
done
