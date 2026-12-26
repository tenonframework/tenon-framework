# Tenon MVC Benchmark

Reproducible MVC benchmark scripts, configurations, and raw results, with a built-in Spring Boot 4 comparison baseline.

## Layout

```
bench/
├── loadtest.go                  Go HTTP/1.1 keep-alive load generator (no third-party deps)
├── run.sh                       One-command runner (Tenon / Spring Boot 4 / comparison)
├── springboot4/                 Standalone Spring Boot 4.2.1 baseline (outside the Tenon build)
│   ├── pom.xml
│   ├── README.md
│   └── src/main/...
├── realworld/                   Real-world benchmark (H2/MyBatis + gRPC + large JSON, outside the Tenon build)
│   ├── proto-api/ / grpc-backend/  Shared pricing service and proto contract
│   ├── tenon-app/ / springboot4-app/  Equivalent business services for both stacks
│   ├── gen-payload.py / Go load generator / summarize.py
│   ├── configs/ / payloads/ / results/
│   └── README.md
├── configs/
│   ├── default/                 Default INFO logging, default business thread pool
│   ├── fixed/                   WARN logging, fixed 22 business threads
│   ├── virtual/                 WARN logging, virtual threads (cap 200)
│   └── overload/                4 threads, queue capacity 8, 300 ms queue timeout
│                                (overload protection verification)
└── results/
    ├── bench-report.md          Full benchmark report, comparison conclusions, and raw data index
    ├── *-warn-*.txt             Raw data after fixing the logging configuration
    ├── overload.txt             Overload results (including status_503 counts)
    ├── tenon-fixed*.txt         Tenon fixed-pool gradient (with 3 repeat runs)
    ├── springboot4*.txt         Spring Boot 4 platform-thread / virtual-thread gradient
    ├── endpoints-*.txt          Multi-endpoint comparison (c=64)
    ├── p0-1-*.txt               Queue-timeout verification and interleaved SB4 comparison
    ├── p0-p1-p2-interleaved.txt Three interleaved Tenon / SB4 rounds after hot-path optimization
    ├── p1-p2-*.txt              Precompilation / pooling re-runs and overload verification
    └── info-baseline/           Early INFO-logging baseline raw data
```

## Usage

Build the two fat jars first (Java 17+ compile baseline; Java 21+ to run virtual threads):

```bash
# Tenon
mvn -pl examples/example-mvc -am package -DskipTests -Dmaven.javadoc.skip=true
# Spring Boot 4 baseline
(cd bench/springboot4 && mvn package -DskipTests)
```

Run the Tenon fixed-pool concurrency sweep (default port 18080, 6 s measurement + 2 s warmup):

```bash
cd bench
./run.sh fixed
# ./run.sh virtual 18080 10 3
# ./run.sh default
# ./run.sh overload 18080 6 2   # slow endpoint /users/slow?ms=400, verifies 503 fail-fast
```

### Spring Boot 4 Comparison

```bash
cd bench
./run.sh compare 18080 6 2      # Tenon fixed + SB4 platform threads + SB4 virtual threads + multi-endpoint comparison
# Or run separately:
./run.sh springboot4 18080 6 2
./run.sh springboot4-virtual 18080 6 2
./run.sh springboot4 18080 6 2 endpoints
```

The `status_503` field in the load generator output counts overload rejections specifically.

Using the load generator directly:

```bash
go build -o /tmp/loadtest bench/loadtest.go
java -Xms1g -Xmx1g -Dconfig.path=bench/configs/fixed/config.yml \
  -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
/tmp/loadtest -c 64 -d 8 -warmup 2 -url http://127.0.0.1:18080/users/1
/tmp/loadtest -c 64 -d 8 -warmup 2 -method POST \
  -H "Content-Type: application/json" \
  -body '{"id":100,"name":"Bench","email":"bench@example.com"}' \
  -url http://127.0.0.1:18080/users
```

### Real-world Scenarios (DB / Remote Calls / Large JSON)

```bash
mvn -pl tenon-app,tenon-data-mybatis,tenon-rpc-grpc -am install -DskipTests -Dmaven.javadoc.skip=true
(cd bench/realworld && mvn -q package -DskipTests)
(cd bench/realworld/springboot4-app && mvn -q package -DskipTests)
cd bench/realworld
./run.sh compare 4 1 2
python3 summarize.py results/realworld-compare-tuned.txt
```

For the full analysis, see [results/bench-report.md](results/bench-report.md); for the baseline projects, see [springboot4/README.md](springboot4/README.md) and [realworld/README.md](realworld/README.md).
