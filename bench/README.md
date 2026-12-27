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
│   ├── default/                 Default INFO logging, default container worker threads
│   ├── fixed/                   WARN logging, 22 Undertow / Tomcat worker threads
│   ├── virtual/                 WARN logging, 200 container worker threads
│   └── overload/                WARN logging, 4 container worker threads (slow endpoint)
└── results/
    ├── bench-report.md          Undertow vs Spring Boot 4 comparison report
    ├── undertow-round1..3.txt   Three interleaved Undertow concurrency-sweep rounds
    ├── springboot4-round1..3.txt Three interleaved SB4 concurrency-sweep rounds
    └── endpoints-*.txt          Multi-endpoint comparison (c=64)
```

## Usage

Build the two fat jars first (Java 17+ compile baseline; Java 25 recommended runtime):

```bash
# Tenon
mvn -pl examples/example-mvc -am package -DskipTests -Dmaven.javadoc.skip=true
# Spring Boot 4 baseline
(cd bench/springboot4 && mvn package -DskipTests)
```

Run the Tenon Undertow concurrency sweep (default port 18080, 6 s measurement + 2 s warmup):

```bash
cd bench
./run.sh fixed
# ./run.sh virtual 18080 10 3
# ./run.sh default
# ./run.sh overload 18080 6 2   # slow endpoint /users/slow?ms=400, container worker saturation
```

### Spring Boot 4 Comparison

```bash
cd bench
./run.sh compare 18080 6 2      # Tenon Undertow + SB4 platform/virtual threads + multi-endpoint comparison
# Or run separately:
./run.sh springboot4 18080 6 2
./run.sh springboot4-virtual 18080 6 2
./run.sh springboot4 18080 6 2 endpoints
```

The `status_503` field in the load generator output counts HTTP 503 responses; with the current container-thread model, Tenon no longer emits its own overload 503 responses and backpressure comes from the container.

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
