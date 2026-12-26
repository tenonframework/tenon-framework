# Real-world Benchmark (H2 / MyBatis / gRPC / Large JSON)

Standalone real-world benchmark suite comparing Tenon and Spring Boot 4.2.1 on a database-backed,
RPC-calling, large-payload application. It is **outside** the Tenon Maven reactor, so Tenon
builds stay Spring-free.

## Architecture

```
                    ┌─────────────────────────────┐
   loadtest.go ───► │ Tenon (19080)  or  SB4 (19081) │ ──► H2 in-memory DB (1000 orders, 20000 items)
   HTTP/1.1         │  MyBatis + HikariCP (22)      │
                    │  Jackson + gRPC client        │ ──► PricingBackend (19090, protobuf/gRPC)
                    └─────────────────────────────┘
```

`proto-api` defines `bench.pricing.PricingService/Quote`; `grpc-backend` is a framework-neutral
gRPC server shared by both stacks, so RPC measurements compare HTTP orchestration and client
integration instead of backend differences.

## Scenarios

| Scenario | Request | What it exercises |
| --- | --- | --- |
| `db` | `GET /api/orders/1` | MyBatis JOIN query, 20 items, 2,459 B JSON |
| `json` | `GET /api/orders/page?size=50` | 1,000 joined rows, 123,916 B JSON response |
| `rpc` | `GET /api/orders/quote?id=1` | DB query + 1 gRPC quote (`RpcContext` propagation on Tenon) |
| `batch` | `POST /api/orders/batch` | 111,716 B JSON request, 50 orders / 1,000 items, transactional batch insert |
| `mixed` | `GET /api/orders/mixed?size=20&rpc=4` | 20 orders + 4 gRPC quotes + 49,855 B JSON |

Concurrency gradient: `c = 1, 8, 22, 64`. Both stacks use `-Xms1g -Xmx1g`, root `WARN`,
22 business/Tomcat threads, 22 HikariCP connections, 2,000 ms queue timeout equivalent
(Tenon `biz-queue-timeout-millis: 5000` after tuning), and byte-for-byte identical responses.

## Build

```bash
# Install latest Tenon artifacts into the local Maven repository
mvn -pl tenon-app,tenon-data-mybatis,tenon-rpc-grpc -am install -DskipTests -Dmaven.javadoc.skip=true

# Build the shared proto/backend and the Tenon application
(cd bench/realworld && mvn -q package -DskipTests)
# Build the Spring Boot 4 application (separate parent POM)
(cd bench/realworld/springboot4-app && mvn -q package -DskipTests)
# Generate the deterministic batch payload (already checked in)
python3 bench/realworld/gen-payload.py
```

## Run

```bash
cd bench/realworld
./run.sh verify                 # smoke test both stacks
./run.sh compare 4 1 2          # 2 interleaved rounds, 4s measure + 1s warmup
./run.sh tenon 4 1              # Tenon only
./run.sh springboot4 4 1        # Spring Boot 4 only
python3 summarize.py results/realworld-compare-tuned.txt
```

Raw results live in `results/`. Full analysis is in [../results/bench-report.md](../results/bench-report.md#9-真实业务场景压测与调优).

## Notes

- **Tenon AOP**: Guice AOP intercepts via subclass proxies, so `@Transactional` service classes
  must not be `final` (`AopModule.AdvisedClassMatcher` skips final types).
- **Batch writes**: each request receives unique order IDs from an atomic sequence so concurrent
  H2 inserts do not collide on fixed primary keys; both stacks use the same logic.
