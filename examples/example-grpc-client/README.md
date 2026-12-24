# example-grpc-client

A runnable HTTP gateway backed by gRPC for Tenon. It exposes `GET /greeter`, injects a `@Remote` proxy, resolves live provider addresses from **etcd**, and propagates `ThreadValue` metadata (`trace-id`) through gRPC headers.

> Pair this example with [`example-grpc-api`](../example-grpc-api/README.md) (shared contract) and [`example-grpc-server`](../example-grpc-server/README.md).

## Requirements

- Java 17+ at runtime (compiled with `--release 17`).
- Maven 3.8+ to build.
- A running etcd v3 server with at least one `example-grpc-server` instance registered.

## Layout

```text
src/main/java/com/example/grpc/
  client/GreeterController.java     GET /greeter HTTP endpoint
  client/GreeterConsumer.java       @Component with injected Greeter proxy and RpcContext propagation
  client/Main.java                  App.start(Main.class, args)
src/main/resources/
  config.yml                        app.port + rpc.grpc + rpc.etcd settings
```

## Run

From the repository root:

```bash
mvn clean package
# Terminal 1: start the provider
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar
# Terminal 2: start the HTTP gateway on port 8082
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0-SNAPSHOT-all.jar
# Terminal 3: call the HTTP endpoint
curl 'http://localhost:8082/greeter?name=Tenon'
curl -H 'X-Trace-Id: demo-trace-01' 'http://localhost:8082/greeter?name=Tenon'
```

Expected output:

```json
{"reply":"Hello, Tenon from greeter-xxxxxxxx","traceId":"demo-trace-01","server":{"instance":"greeter-xxxxxxxx","host":"..."}}
```

If multiple server instances are registered, calls rotate through the discovered `host:port` targets. If no provider is registered, the call fails with `UNAVAILABLE` and is retried according to `rpc.retries`.

To point at another etcd endpoint or HTTP port:

```bash
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0-SNAPSHOT-all.jar \
  --app.port=8084 --rpc.etcd.endpoints=http://127.0.0.1:2379
```

## Configuration highlights

```yaml
app:
  port: 8082
rpc:
  enabled: true
  timeout-millis: 3000
  retries: 2
  propagation:
    enabled: true
    prefix: x-tenon-
  grpc:
    server-enabled: false
    discovery-enabled: true   # resolve targets from ServiceRegistry
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
```

`GrpcTransport` caches one `ManagedChannel` per discovered `host:port` and picks targets round-robin on each attempt (including retries). `GreeterController` reads `X-Trace-Id` (or generates one) and `GreeterConsumer` writes it via `RpcContext.callWith(...)`; `RpcInvoker` converts it to `x-tenon-trace-id` gRPC metadata, and the server restores it into `RpcContext` before dispatch.

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
- [example-grpc-api](../example-grpc-api/README.md)
- [example-grpc-server](../example-grpc-server/README.md)
