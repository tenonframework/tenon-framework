#!/usr/bin/env bash
set -euo pipefail
BENCH=/Users/thc/WorkBuddy/2026-12-18-21-24-15/tenon-framework/bench
ROOT=/Users/thc/WorkBuddy/2026-12-18-21-24-15/tenon-framework
if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
  JAVA="${JAVA_HOME}/bin/java"
else
  JAVA="$(ls -d "$HOME"/dev/jdk*/Contents/Home/bin/java 2>/dev/null | sort -V | tail -1)"
fi
[ -n "$JAVA" ] && [ -x "$JAVA" ] || { echo "No JDK found; set JAVA_HOME" >&2; exit 1; }
PORT=18080
TMP=/tmp/tenon-tomcat-bench/clean
mkdir -p "$TMP" "$BENCH/results"
go build -o "$TMP/loadtest" "$BENCH/loadtest.go"

for round in 1 2; do
  for c in 22 64 128; do
    for stack in tomcat undertow sb4; do
      PID=""
      case "$stack" in
        tomcat)
          "$JAVA" -Xms1g -Xmx1g -Dconfig.path="$BENCH/configs/tomcat/config.yml" \
            -jar "$BENCH/target/tenon-tomcat-bench.jar" > "$TMP/server.log" 2>&1 &
          PID=$! ;;
        undertow)
          "$JAVA" -Xms1g -Xmx1g -Dconfig.path="$BENCH/configs/fixed/config.yml" \
            -jar "$ROOT/examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar" > "$TMP/server.log" 2>&1 &
          PID=$! ;;
        sb4)
          BENCH_PORT="$PORT" BENCH_VIRTUAL=false BENCH_TOMCAT_MAX=22 BENCH_TOMCAT_MIN=22 \
            "$JAVA" -Xms1g -Xmx1g -jar "$BENCH/springboot4/target/springboot4-bench.jar" > "$TMP/server.log" 2>&1 &
          PID=$! ;;
      esac
      for i in $(seq 1 30); do
        if curl -s --max-time 1 -o /dev/null "http://127.0.0.1:$PORT/users/1"; then break; fi
        sleep 0.5
      done
      out="$BENCH/results/clean-${stack}-c${c}-r${round}.txt"
      "$TMP/loadtest" -c "$c" -d 6 -warmup 2 -url "http://127.0.0.1:$PORT/users/1" | tee "$out"
      kill -9 "$PID" 2>/dev/null || true
      wait "$PID" 2>/dev/null || true
      sleep 1
    done
  done
done
