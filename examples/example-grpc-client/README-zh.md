# example-grpc-client

Tenon 的 HTTP → gRPC 网关示例：对外提供 `GET /greeter`，注入 `@Remote` 代理，从 **etcd** 发现可用服务实例，并通过 gRPC 元数据传播 `ThreadValue` 上下文（`trace-id`）。

> 请配合 [`example-grpc-api`](../example-grpc-api/README-zh.md)（共享契约）与 [`example-grpc-server`](../example-grpc-server/README-zh.md) 一起运行。

## 环境要求

- Java 17+（编译基线 `--release 17`）。
- Maven 3.8+。
- 已启动 etcd v3，且至少有一个 `example-grpc-server` 实例完成注册。

## 目录结构

```text
src/main/java/com/example/grpc/
  client/GreeterController.java     GET /greeter HTTP 接口
  client/GreeterConsumer.java       注入 Greeter 代理并传播 RpcContext 的 @Component
  client/Main.java                  App.start(Main.class, args)
src/main/resources/
  config.yml                        app.port + rpc.grpc + rpc.etcd 配置
```

## 运行

在仓库根目录执行：

```bash
mvn clean package
# 终端 1：启动服务端
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar
# 终端 2：启动 HTTP 网关（默认 8082 端口）
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0-SNAPSHOT-all.jar
# 终端 3：调用 HTTP 接口
curl 'http://localhost:8082/greeter?name=Tenon'
curl -H 'X-Trace-Id: demo-trace-01' 'http://localhost:8082/greeter?name=Tenon'
```

预期返回：

```json
{"reply":"Hello, Tenon from greeter-xxxxxxxx","traceId":"demo-trace-01","server":{"instance":"greeter-xxxxxxxx","host":"..."}}
```

注册多个服务端实例时，每次调用（含重试）会轮询不同的 `host:port`。若没有任何可用实例，调用会返回 `UNAVAILABLE` 并按 `rpc.retries` 重试。

指定其它 etcd 地址或 HTTP 端口：

```bash
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0-SNAPSHOT-all.jar \
  --app.port=8084 --rpc.etcd.endpoints=http://127.0.0.1:2379
```

## 配置说明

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
    discovery-enabled: true   # 从 ServiceRegistry 解析目标地址
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
```

`GrpcTransport` 为每个发现的 `host:port` 缓存一个 `ManagedChannel`，并在每次调用时轮询选择目标。`GreeterController` 读取 `X-Trace-Id`（缺失时自动生成一个），`GreeterConsumer` 通过 `RpcContext.callWith(...)` 将其写入 `ThreadValue` 作用域，`RpcInvoker` 将其转换为 `x-tenon-trace-id` gRPC 元数据，服务端在分发前还原到 `RpcContext`。

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
- [example-grpc-api](../example-grpc-api/README-zh.md)
- [example-grpc-server](../example-grpc-server/README-zh.md)
