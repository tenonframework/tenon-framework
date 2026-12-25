# Remote calls (RPC and gRPC)

Tenon provides two layered modules for remote procedure calls:

- `tenon-rpc` — transport-neutral proxy, timeout, retry, `ThreadValue` metadata propagation and the `ServiceRegistry` SPI.
- `tenon-rpc-grpc` — a gRPC transport and embedded Netty gRPC server built on gRPC Java 1.86.
- `tenon-rpc-registry-etcd` — optional etcd v3 service registry with lease keep-alive, watch and periodic convergence.

Both register themselves through the `TenonModuleProvider` SPI. Adding `tenon-rpc-grpc` to the classpath automatically binds the gRPC transport and starts the server when `@RpcService` components exist.

## Dependencies

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-rpc-grpc</artifactId>
</dependency>
```

`tenon-rpc-grpc` depends on `tenon-rpc`, so both modules are pulled in with one declaration.

## Define a remote contract

```java
@Remote("example.Greeter")
public interface Greeter {
    String greet(GreetingRequest request);

    void notifyMessage(String message);

    @RemoteMethod(name = "Ping", timeoutMillis = 2000, retries = 0)
    String ping();
}
```

- `@Remote.value()` is the service name; when omitted, the interface canonical name is used. `group` and `version` are available for transports that need them.
- `@RemoteMethod` overrides the remote method name, per-call timeout and per-call retry count. When `name` is omitted, the Java method name is used.

## Implement the service

```java
@RpcService
public class GreeterImpl implements Greeter {
    @Override
    public String greet(GreetingRequest request) {
        return "Hello " + request.name();
    }
    // ...
}
```

`@RpcService` components are discovered when `ContextRefreshedEvent` fires and exposed by the embedded gRPC server. Service methods are matched by exact name, `@RemoteMethod(name = ...)`, or a gRPC-style capitalized name (`sayHello` also matches `SayHello`).

## Consume the service

Declare a field of the `@Remote` interface type in any Tenon component — the proxy is injected automatically:

```java
@Component
public class GreetingController {
    private Greeter greeter; // injected by RpcModule

    public String hello() {
        return greeter.greet(new GreetingRequest("Tenon", 25));
    }
}
```

Or obtain a client programmatically:

```java
Greeter greeter = appContext.getBean(RpcClientRegistry.class).get(Greeter.class);
```

## Configuration

```yaml
rpc:
  enabled: true
  timeout-millis: 3000
  retries: 2
  retry-delay-millis: 100
  retry-on: [timeout, connect, unavailable]
  propagation:
    enabled: true
    prefix: x-tenon-
  grpc:
    enabled: true
    server-enabled: true
    server-host: 0.0.0.0
    server-port: 50051
    client-target: localhost:50051
    advertise-host: 127.0.0.1
    registry-enabled: true
    discovery-enabled: true
    max-inbound-message-size: 4194304
    use-tls: false
    shutdown-timeout-seconds: 5
    server-executor: virtual
    server-executor-threads: 0
    compression: none
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
    ttl-seconds: 15
    connect-timeout-millis: 3000
    refresh-interval-seconds: 5
```

| Key | Default | Description |
| --- | --- | --- |
| `rpc.enabled` | `true` | Disables client proxy creation when `false` |
| `rpc.timeout-millis` | `3000` | Default deadline for every call |
| `rpc.retries` | `2` | Retries after the initial attempt |
| `rpc.retry-delay-millis` | `100` | Fixed delay between attempts |
| `rpc.retry-on` | `[timeout, connect, unavailable]` | Retryable categories; `all` enables all retryable failures |
| `rpc.propagation.enabled` | `true` | Enables `RpcContext` metadata propagation |
| `rpc.propagation.prefix` | `x-tenon-` | Wire key prefix for propagated headers |
| `rpc.grpc.enabled` | `true` | Enables the gRPC transport |
| `rpc.grpc.server-enabled` | `true` | Starts the embedded gRPC server on context refresh |
| `rpc.grpc.server-host` / `server-port` | `0.0.0.0` / `50051` | Server bind address |
| `rpc.grpc.client-target` | `localhost:50051` | `ManagedChannelBuilder.forTarget` target when no registry is used |
| `rpc.grpc.advertise-host` | auto-detected | Host published to the registry (empty detects a non-loopback local address) |
| `rpc.grpc.registry-enabled` | `true` | Publish discovered `@RpcService` instances when a `ServiceRegistry` is bound |
| `rpc.grpc.discovery-enabled` | `true` | Resolve client targets through `ServiceRegistry` when bound |
| `rpc.grpc.max-inbound-message-size` | `4194304` | Maximum gRPC message size |
| `rpc.grpc.use-tls` | `false` | Uses TLS instead of plaintext for client channels |
| `rpc.grpc.shutdown-timeout-seconds` | `5` | Graceful shutdown wait |
| `rpc.grpc.server-executor` | `virtual` | Business executor: `virtual` (virtual threads), `fixed` (bounded pool) or `direct` (Netty EventLoop, not recommended) |
| `rpc.grpc.server-executor-threads` | `0` | Maximum threads for `fixed` / Java 17–24 fallback; `0` auto-sizes to `max(16, cpus * 2)` |
| `rpc.grpc.compression` | `none` | Message compression: `none` or `gzip` (applied to both client calls and server responses) |
| `rpc.etcd.enabled` | `true` | Binds the etcd registry when the module is on the classpath |
| `rpc.etcd.endpoints` | `[http://127.0.0.1:2379]` | etcd v3 client endpoints |
| `rpc.etcd.prefix` | `/tenon/rpc` | Key prefix for registered instances |
| `rpc.etcd.ttl-seconds` | `15` | Lease TTL; kept alive in the background |
| `rpc.etcd.connect-timeout-millis` | `3000` | etcd client connect / operation timeout |
| `rpc.etcd.refresh-interval-seconds` | `5` | Periodic cache convergence interval |

All scalar leaves support `${key}` placeholders, `config-<app.env>.yml` profiles and external overrides.

## Service discovery with etcd

Add `tenon-rpc-registry-etcd` on both provider and consumer classpaths:

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-rpc-registry-etcd</artifactId>
</dependency>
```

- On `ContextRefreshedEvent`, `GrpcServerLifecycle` registers every `@RpcService` as a `ServiceInstance` under `<prefix>/<service>/<host>:<port>` with a JSON payload (`group`, `version`, metadata). `EtcdServiceRegistry` acquires a dedicated lease and keeps it alive until shutdown, when the key is deleted and the lease revoked.
- On each call, `GrpcTransport` calls `ServiceRegistry.discover(service, group, version)`, caches one `ManagedChannel` per `host:port`, and selects targets round-robin (including retries). An empty result raises a retryable `UNAVAILABLE` `RpcException`.
- The cache is primed by a prefix `Get`, updated by a prefix `Watch` and periodically reconciled; it therefore survives provider restarts and lease expirations without hammering etcd on every call.
- To opt out on a client that only needs a static target, set `rpc.grpc.discovery-enabled: false`; to opt out of registration on a server, set `rpc.grpc.registry-enabled: false` or `rpc.etcd.enabled: false`.

See `examples/example-grpc-api` (shared contract), `examples/example-grpc-server` and `examples/example-grpc-client` (each with English and Chinese READMEs) for runnable end-to-end examples.

## Protobuf (.proto) services

`tenon-rpc-grpc` supports standard protobuf-generated gRPC services alongside the JSON envelope protocol. Both styles share one embedded server, port, business executor, compression, registry and shutdown lifecycle:

1. Compile `.proto` files with `protobuf-maven-plugin` (see `examples/example-proto-api/pom.xml`), using `protoc` 3.25.9 and `protoc-gen-grpc-java` 1.86.0 to match the framework's dependency versions.
2. Annotate the generated `*ImplBase` subclass with `@Component` (or bind it explicitly in Guice). `GrpcServerLifecycle` discovers every `io.grpc.BindableService` binding and registers it under its fully qualified service name (e.g. `example.proto.Greeter`) with metadata `protocol=proto`.
3. On the client, inject `GrpcTransport` and create a generated stub with `transport.stub(serviceName, MyServiceGrpc::newBlockingStub)`, applying standard stub options such as `withDeadlineAfter(...)`. The transport resolves providers via `ServiceRegistry`, attaches `RpcContext` metadata on each call and honors `rpc.grpc.compression`.

`RpcContextServerInterceptor` re-binds incoming `x-tenon-*` metadata around every protobuf service callback, so `RpcContext.get(...)` works inside generated service implementations even on Java 25 virtual threads.

See `examples/example-proto-api`, `examples/example-proto-server` and `examples/example-proto-client` for a runnable end-to-end protobuf example.

## Performance tuning

- **Isolated business executor**: by default (`server-executor: virtual`) service methods never run on Netty EventLoop threads, so slow queries or blocking IO cannot stall HTTP/2 frame processing. On Java 17–24, `virtual` automatically falls back to a bounded daemon pool (size `max(16, cpus * 2)` or `server-executor-threads`). Use `fixed` to pin an explicit pool size, or `direct` only for non-blocking benchmarks. The pool is shut down after the gRPC server finishes draining on `@PreDestroy`.
- **Single-pass JSON envelope**: arguments and results are embedded as native JSON nodes (`args` / `result`) instead of double-escaped JSON strings, reducing allocation and wire size. Legacy `argsJson` / `resultJson` envelopes are still decoded and emitted for peers built with older versions. Dispatch uses precompiled `MethodHandle` spreaders, and `Metadata.Key` instances are cached.
- **Optional gzip compression**: set `compression: gzip` on both provider and consumer to compress large payloads; gRPC Java 1.86 ships with gzip decompression but no compressor, so `tenon-rpc-grpc` registers `GzipCompressor` for both directions. Keep `none` (default) for small low-latency calls where compression cost exceeds bandwidth savings.

## ThreadValue propagation

`RpcContext` stores logical metadata in a `ThreadValue` (Scoped Value on Java 25, ThreadLocal otherwise):

```java
RpcContext.put("trace-id", "abc-123");
greeter.greet(request);          // sent as x-tenon-trace-id
RpcContext.get("trace-id");      // still "abc-123" in the caller scope
```

On the server, the gRPC handler re-binds the received headers via `RpcContext.callWith(...)` before invoking the target method, so `RpcContext.get("trace-id")` works in the service implementation. When passing work to a plain new thread, use `RpcContext.wrap(runnable)` or `RpcContext.wrap(callable)` to capture and re-bind the metadata explicitly.

## Timeout and retry

- `RpcInvoker` resolves the effective timeout and retry count from `@RemoteMethod` overrides or the global `rpc` settings.
- gRPC enforces the deadline natively (`CallOptions.withDeadlineAfter`); custom transports that return `supportsTimeout() == false` are wrapped on a daemon executor with a `Future` deadline.
- Failures are retried only when the transport marks them `retryable()` **and** their status/category matches `rpc.retry-on`. Statuses containing `deadline`/`timeout` map to `timeout`, `unavailable` to `unavailable`, and `connect`/`connection` to `connect`.
- Transport errors are surfaced as `RpcException` with `status()` and `retryable()`.

## Protocol notes

`tenon-rpc-grpc` uses one generic unary method, `tenon.rpc.RpcService/Invoke`, carrying a JSON envelope (`service`, `method`, `args`, `result`, `headers`, `errorCode`, `errorMessage`, `retryable`; legacy string `argsJson` / `resultJson` fields remain supported) over Netty HTTP/2. This avoids protobuf code generation for each `@Remote` interface while keeping standard gRPC deadlines, metadata and transports. Arguments and return values are serialized by Jackson (`JavaTimeModule` registered); generic collection element types and streaming RPCs are not covered by this generic envelope.

## Lifecycle

`GrpcServerLifecycle` listens for `ContextRefreshedEvent` and binds the port once the Guice container is ready. Both the server and the client channel shut down through `@PreDestroy` callbacks during `app.shutdown`.

## Next steps

- [Scoped values: ThreadValue](/guide/thread-value)
- [Configuration](/guide/configuration)
- [Testing](/guide/testing)
