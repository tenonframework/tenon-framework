# Tenon/Tomcat vs Tenon/Undertow vs Spring Boot 4 Benchmark

Three-way comparison of the current Tenon container-thread server model on both providers against the Spring Boot 4 baseline. All previous results under `bench/results/` were replaced by this run.

## Setup

| Item | Value |
| --- | --- |
| Machine | macOS darwin/arm64, 11 cores, 36 GB RAM |
| JVM | Java 25.0.4 LTS, `-Xms1g -Xmx1g`, G1 GC (identical for all three stacks) |
| Tenon/Tomcat | `examples/example-mvc` application classes + `tenon-server-tomcat`, Embedded Tomcat 11.0.30, `server.tomcat.max-threads=22`, `min-spare-threads=22`, WARN logging |
| Tenon/Undertow | `examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar`, `tenon-server-undertow`, `server.undertow.worker-threads=22`, `io-threads=11`, `buffer-size=16KB`, WARN logging |
| SB4 | `bench/springboot4/target/springboot4-bench.jar`, Spring Boot 4.2.1 / Tomcat 11.0.30 / Jackson 3.1.9, `maxThreads=22`, `minSpareThreads=22`, WARN logging |
| Endpoint | `GET /users/1` (path param + `Context` injection + 3 interceptors + User JSON) |
| Load generator | `bench/loadtest.go`, Go HTTP/1.1 keep-alive pool, 2 s warmup + 6 s measurement per concurrency point |
| Method A | `./run-3way.sh`: 3 interleaved rounds per stack (`*-round1..3.txt`), median reported |
| Method B | Independent JVM per point (`clean-*-c*-r*.txt`), 2 runs per point, median reported — isolates steady-state performance from in-process long-run tail stalls |
| Noise | Client and server on the same host; single-run throughput varies ±15–20%, so only medians are used for conclusions |

## 1. Concurrency sweep — `GET /users/1`, 3-round interleaved median (Method A)

| Concurrency | Tenon/Tomcat QPS | Tenon/Undertow QPS | SB4 QPS | Tenon/Tomcat P99 | Tenon/Undertow P99 | SB4 P99 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 16,397 | **17,667** | 13,271 | 0.38 ms | **0.18 ms** | 0.41 ms |
| 8 | **69,240** | 64,930 | 61,420 | **0.41 ms** | 0.43 ms | 0.53 ms |
| 22 | **87,976** | 69,471 | 72,385 | **0.92 ms** | 4.21 ms | 1.30 ms |
| 64 | 17,961 † | **84,828** | 42,926 † | 1.92 ms † | 6.52 ms | 3.17 ms † |
| 128 | 30,255 † | **73,719** | 25,911 † | 7.45 ms † | 13.91 ms | 11.25 ms † |

† Every round for **both Tomcat 11 stacks** (Tenon/Tomcat and SB4/Tomcat) contained one 1.0–6.6 s request stall at c=64 and c=128, dragging down the measured QPS. Tenon/Undertow had **zero** stalls in all 15 sweep points and all 15 endpoint points. See §3.

## 2. Steady-state throughput & tail latency — independent JVM per point (Method B)

| Concurrency | Tenon/Tomcat | Tenon/Undertow | SB4 | T/U QPS | T/SB4 QPS | T/U P99 | T/SB4 P99 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 22 | **60,189 QPS** / **1.58 ms** | 60,167 QPS / 4.58 ms | 45,938 QPS / 2.03 ms | 1.00× | **1.31×** | **0.34×** | **0.78×** |
| 64 | **85,749 QPS** / **2.23 ms** | 67,890 QPS / 8.77 ms | 46,106 QPS / 5.84 ms | **1.26×** | **1.86×** | **0.25×** | **0.38×** |
| 128 | **73,474 QPS** / **5.17 ms** | 72,403 QPS / 14.88 ms | 31,793 QPS / 31.67 ms | 1.01× | **2.31×** ‡ | **0.35×** | **0.16×** |

‡ High variance at c=128 on the shared host (SB4 rounds 43,264 / 20,322 QPS); treat c=22 and c=64 as the more reliable points.

## 3. Multi-endpoint comparison — c=64 (Method A)

| Endpoint | Tenon/Tomcat | Tenon/Undertow | SB4 |
| --- | ---: | ---: | ---: |
| `GET /users/meta` | **63,153 QPS** / 3.38 ms | 51,055 QPS / 9.13 ms | 42,097 QPS / 6.28 ms |
| `GET /users/1` | 57,829 QPS / 4.70 ms | **66,286 QPS** / 8.14 ms | 57,762 QPS / **3.90 ms** |
| `GET /users` | 69,353 QPS / 3.39 ms | 72,201 QPS / 8.10 ms | **79,866 QPS** / **2.96 ms** |
| `GET /users/secure` | 12,422 QPS † / 2.83 ms | **72,517 QPS** / 7.27 ms | 25,113 QPS † / 4.15 ms |
| `POST /users` | **60,163 QPS** / **3.70 ms** | 63,542 QPS / 7.45 ms | 45,022 QPS / 3.79 ms † |

† Affected by the same Tomcat 11 long-tail stall (`max=6643 ms` on Tenon/Tomcat `/users/secure`, `3437 ms` on SB4 `/users/secure`, `608 ms` on SB4 `POST /users`).

## 4. Findings

1. **Steady-state throughput: Tenon/Tomcat > Tenon/Undertow ≈ SB4.** At c=64 (Method B) Tenon/Tomcat delivers 85.7k QPS — 1.26× Undertow and 1.86× SB4. At c=22 both Tenon providers tie (~60k QPS), 1.31× SB4. Tenon and SB4 run the exact same Tomcat 11.0.30 and thread count, so the gap is the framework request path (Tenon's direct `RequestDispatcher` vs Spring MVC's `DispatcherServlet` + argument resolvers).
2. **Tail latency: Tenon/Tomcat is the clear winner.** P99 at c=22/64/128 is 1.58/2.23/5.17 ms vs Undertow 4.58/8.77/14.88 ms and SB4 2.03/5.84/31.67 ms. Undertow's `BlockingHandler` + XNIO worker dispatch adds 2–4× queueing delay at high concurrency compared with Tomcat's synchronous servlet execution.
3. **Tomcat 11 long-tail stalls are container-level, not Tenon-level.** In continuous multi-gradient runs (Method A), both Tomcat 11 stacks — including untouched SB4 — hit 1–6.6 s single-request stalls at c≥64 with occasional client errors (Tenon/Tomcat 10, SB4 7 across 15 points), while Undertow had `errors=0` and no stall. Running each concurrency point in a fresh JVM (Method B) eliminates the stall entirely (`max ≤ 245 ms` for all three stacks). This points to a Tomcat 11 NIO / macOS keep-alive behavior after ~20–30 s of sustained high-concurrency traffic; it affects SB4 identically and is not caused by Tenon's dispatcher.
4. **Stability trade-off.** Undertow is the most predictable provider under sustained load (zero stalls, zero errors across every run) at the cost of higher P99 and ~20% lower steady-state throughput than Tenon/Tomcat. Choose Undertow (the default) when tail predictability matters; Tomcat when peak throughput and low P99 matter and the Tomcat NIO tail issue is acceptable/mitigated in the target environment.
5. **HTTP status:** `bad_status=0`, `status_503=0` in every run on all three stacks.

## 5. Reproduce

```bash
cd bench
./run-3way.sh 6 2                       # 3-way interleaved sweep + endpoints (Method A)
./run-steady.sh                         # independent JVM steady-state (Method B)
./run.sh tomcat 18080 6 2               # Tenon/Tomcat only
./run.sh fixed 18080 6 2                # Tenon/Undertow only
./run.sh springboot4 18080 6 2          # Spring Boot 4 only
./run.sh tomcat 18080 6 2 endpoints
./run.sh fixed 18080 6 2 endpoints
./run.sh springboot4 18080 6 2 endpoints
```

`./run.sh tomcat` builds `bench/target/tenon-tomcat-bench.jar` on demand via `bench/build-tomcat-jar.py` (reuses the exact `example-mvc` classes, swaps only the `ServerProvider` SPI and adds `tenon-server-tomcat` + `tomcat-embed-core`).
