# example-proto-server

Tenon 的 protobuf gRPC 服务端示例。`GreeterProtoImpl` 继承生成的 `GreeterGrpc.GreeterImplBase`（即 `io.grpc.BindableService`）并标注 `@Component`；`GrpcServerLifecycle` 会自动发现它，并与 `@RpcService` 共用同一个内置 gRPC 服务器、端口、业务线程池、压缩配置和 etcd 注册中心。

> 请配合 [`example-proto-api`](../example-proto-api/README-zh.md)（生成的契约）与 [`example-proto-client`](../example-proto-client/README-zh.md) 一起运行。

## 环境要求

- Java 17+（编译基线 `--release 17`）。
- Maven 3.8+。
- 本地 etcd v3 服务（默认 `http://127.0.0.1:2379`）。

## 目录结构

```text
src/main/java/com/example/proto/server/
  GreeterProtoImpl.java             @Component，继承 GreeterGrpc.GreeterImplBase
  Main.java                         App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd 配置
```

## 运行

在仓库根目录执行：

```bash
mvn clean package
java -jar examples/example-proto-server/target/example-proto-server-1.0.0-SNAPSHOT-all.jar
```

查看 etcd 中注册的 protobuf 服务：

```bash
etcdctl --endpoints=http://127.0.0.1:2379 get --prefix /tenon/rpc/example.proto.Greeter
```

服务名是 `example.proto.Greeter`，元数据包含 `protocol=proto`。服务端会通过 gRPC `x-tenon-trace-id` 元数据接收并回显 `RpcContext` 中的 `trace-id`。

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
- [example-proto-api](../example-proto-api/README-zh.md)
- [example-proto-client](../example-proto-client/README-zh.md)
