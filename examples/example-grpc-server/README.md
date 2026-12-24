# example-grpc-server

A runnable gRPC provider example for Tenon. It exposes a `@RpcService` implementation over the embedded gRPC server and registers itself into **etcd** with a lease so consumers can discover it dynamically.

> Pair this example with [`example-grpc-api`](../example-grpc-api/README.md) (shared contract) and [`example-grpc-client`](../example-grpc-client/README.md).

## Requirements

- Java 17+ at runtime (compiled with `--release 17`).
- Maven 3.8+ to build.
- A local etcd v3 server (default `http://127.0.0.1:2379`).

Start etcd locally:

```bash
etcd --data-dir /tmp/tenon-etcd \
  --listen-client-urls http://127.0.0.1:2379 \
  --advertise-client-urls http://127.0.0.1:2379
```

Verify with `etcdctl --endpoints=http://127.0.0.1:2379 endpoint health`.

## Layout

```text
src/main/java/com/example/grpc/
  server/GreeterImpl.java           @RpcService implementation
  server/Main.java                  App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd settings
```

## Run

From the repository root:

```bash
mvn clean package
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar
```

To start a second provider instance (useful for observing round-robin discovery):

```bash
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar \
  --app.port=8083 --rpc.grpc.server-port=50052
```

Inspect registered keys in etcd:

```bash
etcdctl --endpoints=http://127.0.0.1:2379 get --prefix /tenon/rpc
```

## Configuration highlights

```yaml
rpc:
  grpc:
    server-enabled: true
    server-port: 50051
    advertise-host: 127.0.0.1   # host written to etcd
    registry-enabled: true      # publish @RpcService instances to ServiceRegistry
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
    ttl-seconds: 15             # lease TTL; kept alive automatically
```

Keys are stored as `<prefix>/<service>/<host>:<port>` with JSON instance metadata. Each registration owns an etcd lease whose keep-alive stream runs in the background; on JVM shutdown the key is deleted and the lease revoked.

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
- [example-grpc-api](../example-grpc-api/README.md)
- [example-grpc-client](../example-grpc-client/README.md)
