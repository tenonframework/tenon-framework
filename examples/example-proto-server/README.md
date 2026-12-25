# example-proto-server

A runnable protobuf gRPC provider example. `GreeterProtoImpl` extends the generated `GreeterGrpc.GreeterImplBase` (a `io.grpc.BindableService`) and is annotated with `@Component`; Tenon's `GrpcServerLifecycle` discovers it automatically and serves it on the same embedded gRPC server, port, executor, compression and etcd registry as `@RpcService` beans.

> Pair this example with [`example-proto-api`](../example-proto-api/README.md) (generated contract) and [`example-proto-client`](../example-proto-client/README.md).

## Requirements

- Java 17+ at runtime (compiled with `--release 17`).
- Maven 3.8+ to build.
- A local etcd v3 server (default `http://127.0.0.1:2379`).

## Layout

```text
src/main/java/com/example/proto/server/
  GreeterProtoImpl.java             @Component extending GreeterGrpc.GreeterImplBase
  Main.java                         App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd settings
```

## Run

From the repository root:

```bash
mvn clean package
java -jar examples/example-proto-server/target/example-proto-server-1.0.0-SNAPSHOT-all.jar
```

Inspect the registered protobuf service in etcd:

```bash
etcdctl --endpoints=http://127.0.0.1:2379 get --prefix /tenon/rpc/example.proto.Greeter
```

The service is registered as `example.proto.Greeter` with metadata `protocol=proto`. The provider echoes the `trace-id` propagated in `RpcContext` via gRPC `x-tenon-trace-id` metadata.

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
- [example-proto-api](../example-proto-api/README.md)
- [example-proto-client](../example-proto-client/README.md)
