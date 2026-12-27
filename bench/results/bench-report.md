# Undertow vs Spring Boot 4 Benchmark

All previous results under `bench/results/` were removed; this report contains a fresh comparison of the current Tenon container-thread server model (Undertow provider) against the Spring Boot 4 baseline.

## Setup

| Item | Value |
| --- | --- |
| Machine | macOS darwin/arm64, 11 cores, 36 GB RAM |
| JVM | Java 25.0.4 LTS, `-Xms1g -Xmx1g`, G1 GC (same JVM for both stacks) |
| Tenon artifact | `examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar` (12 MB), `tenon-server-undertow`, `app.worker-threads: 22`, WARN logging |
| SB4 artifact | `bench/springboot4/target/springboot4-bench.jar` (19 MB), Spring Boot 4.2.1 / Tomcat 11 / Jackson 3.1.9, Tomcat `maxThreads=22`, WARN logging |
| Endpoint | `GET /users/1` (path param + `Context` injection + 3 interceptors + User JSON) |
| Load generator | `bench/loadtest.go`, Go HTTP/1.1 keep-alive pool, 2 s warmup + 6 s measurement per concurrency point |
| Method | 3 interleaved rounds per stack (`undertow-round1..3.txt`, `springboot4-round1..3.txt`), median reported |
| Noise | Client and server on the same host; single-run throughput varies roughly ±15–20%, so only medians are used for conclusions |

## 1. Concurrency sweep — `GET /users/1` (3-round median)

| Concurrency | Undertow QPS | Undertow P99 | SB4 QPS | SB4 P99 | QPS ratio (U/SB4) | P99 ratio (U/SB4) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | **13,379** | **0.39 ms** | 11,543 | 0.52 ms | **1.16×** | 0.75× |
| 8 | **50,298** | **0.76 ms** | 44,736 | 0.90 ms | **1.12×** | 0.84× |
| 22 | 50,425 | 4.17 ms | **56,841** | **1.92 ms** | 0.89× | 2.17× |
| 64 | **56,672** | 9.01 ms | 54,594 | **4.97 ms** | 1.04× | 1.81× |
| 128 | **57,056** | 16.37 ms | 52,064 | **8.04 ms** | 1.10× | 2.04× |

Raw QPS per round (c=1, 8, 22, 64, 128):

| Round | Undertow | SB4 |
| --- | --- | --- |
| 1 | 14,697 / 52,654 / 55,222 / 56,672 / 59,489 | 11,796 / 44,736 / 56,841 / 49,600 / 52,064 |
| 2 | 13,379 / 50,298 / 50,425 / 46,495 / 57,056 | 11,315 / 44,346 / 45,852 / 59,758 / 57,155 |
| 3 | 11,374 / 27,611 / 33,677 / 60,335 / 45,001 | 11,543 / 46,319 / 58,313 / 54,594 / 46,040 |

## 2. Multi-endpoint comparison — c=64

| Endpoint | Undertow QPS | Undertow P99 | SB4 QPS | SB4 P99 | QPS ratio |
| --- | ---: | ---: | ---: | ---: | ---: |
| `GET /users/meta` | **45,090** | 11.25 ms | 39,674 | **6.62 ms** | **1.14×** |
| `GET /users/1` | **67,732** | **7.10 ms** | 31,095 | 8.67 ms | **2.18×** |
| `GET /users` | **63,336** | 8.29 ms | 51,959 | **6.86 ms** | **1.22×** |
| `GET /users/secure` | 50,089 | 10.15 ms | **55,784** | **5.83 ms** | 0.90× |
| `POST /users` | 46,067 | 10.96 ms | **51,077** | **5.93 ms** | 0.90× |

Raw data: `results/endpoints-undertow.txt`, `results/endpoints-springboot4.txt`.

## 3. Findings

- **Throughput is competitive.** Undertow leads at low concurrency (1.16× at c=1, 1.12× at c=8) and is within ±10% of SB4 at c=22..128 on the median of `GET /users/1`; on the endpoint sweep it leads on 3 of 5 endpoints (`/users/meta`, `/users/1`, `/users`).
- **SB4 has clearly lower tail latency at high concurrency.** P99 is about 1.8–2.2× lower from c=22 upward (1.92 vs 4.17 ms at c=22; 4.97 vs 9.01 ms at c=64; 8.04 vs 16.37 ms at c=128). With both stacks pinned to 22 request threads, Undertow's XNIO worker dispatch plus blocking exchange sink adds queueing delay under load.
- **POST / JSON serialization is where SB4 pulls ahead** (51,077 vs 46,067 QPS, 5.93 vs 10.96 ms P99), consistent with Jackson 3 / Spring MVC's optimized request-body path.
- **Stability:** `errors=0`, `bad_status=0`, `status_503=0` in every run on both stacks. No custom overload rejection exists in the current container-thread model; backpressure is delegated to Undertow XNIO workers and Tomcat's `maxThreads` / `acceptCount`.
- **Variance:** single rounds fluctuate significantly on this shared host (e.g. Undertow round 3 c=8/c=22), so the medians above are the reliable figures.

## 4. Reproduce

```bash
cd bench
./run.sh fixed 18080 6 2            # Tenon / Undertow concurrency sweep
./run.sh springboot4 18080 6 2      # SB4 concurrency sweep
./run.sh fixed 18080 6 2 endpoints  # Tenon / Undertow multi-endpoint
./run.sh springboot4 18080 6 2 endpoints
```
