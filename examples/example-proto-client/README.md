# example-proto-client

A runnable HTTP gateway calling a protobuf gRPC service generated from `greeter.proto`. `ProtoGreeterConsumer` uses `GrpcTransport.stub("example.proto.Greeter", GreeterGrpc::newBlockingStub)`, which resolves provider instances from etcd and attaches current `RpcContext` metadata (`x-tenon-*`) on every call.

> Pair this example with [`example-proto-api`](../example-proto-api/README.md) and [`example-proto-server`](../example-proto-server/README.md).

## Run

Start etcd and `example-proto-server` first, then from the repository root:

```bash
mvn clean package
java -jar examples/example-proto-client/target/example-proto-client-1.0.0-SNAPSHOT-all.jar
```

Call the HTTP endpoint:

```bash
curl -H "X-Trace-Id: proto-trace-01" "http://127.0.0.1:8084/proto-greeter?name=Tenon"
```

The response contains `reply`, the echoed `traceId` and the provider `server` instance. The `X-Trace-Id` header is written into `RpcContext` by the controller, propagated as `x-tenon-trace-id` gRPC metadata by `GrpcTransport`, re-bound by `RpcContextServerInterceptor` on the server, and echoed back in `HelloReply.trace_id`.

## Layout

```text
src/main/java/com/example/proto/client/
  ProtoGreeterConsumer.java         generated blocking stub via GrpcTransport.stub(...)
  ProtoGreeterController.java       GET /proto-greeter?name=...
  Main.java                         App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd settings
```

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
- [example-proto-api](../example-proto-api/README.md)
- [example-proto-server](../example-proto-server/README.md)
