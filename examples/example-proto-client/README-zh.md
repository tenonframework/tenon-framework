# example-proto-client

调用 `greeter.proto` 生成的 protobuf gRPC 服务的 HTTP 网关示例。`ProtoGreeterConsumer` 使用 `GrpcTransport.stub("example.proto.Greeter", GreeterGrpc::newBlockingStub)`，通过 etcd 发现服务实例，并在每次调用时自动附加当前 `RpcContext` 的 `x-tenon-*` 元数据。

> 请配合 [`example-proto-api`](../example-proto-api/README-zh.md) 与 [`example-proto-server`](../example-proto-server/README-zh.md) 一起运行。

## 运行

先启动 etcd 与 `example-proto-server`，再在仓库根目录执行：

```bash
mvn clean package
java -jar examples/example-proto-client/target/example-proto-client-1.0.0-SNAPSHOT-all.jar
```

调用 HTTP 接口：

```bash
curl -H "X-Trace-Id: proto-trace-01" "http://127.0.0.1:8084/proto-greeter?name=Tenon"
```

响应包含 `reply`、回显的 `traceId` 以及提供服务的 `server` 实例。`X-Trace-Id` 由控制器写入 `RpcContext`，经 `GrpcTransport` 作为 `x-tenon-trace-id` gRPC 元数据传递，由服务端 `RpcContextServerInterceptor` 重新绑定，最后通过 `HelloReply.trace_id` 回显。

## 目录结构

```text
src/main/java/com/example/proto/client/
  ProtoGreeterConsumer.java         通过 GrpcTransport.stub(...) 创建 blocking stub
  ProtoGreeterController.java       GET /proto-greeter?name=...
  Main.java                         App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd 配置
```

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
- [example-proto-api](../example-proto-api/README-zh.md)
- [example-proto-server](../example-proto-server/README-zh.md)
