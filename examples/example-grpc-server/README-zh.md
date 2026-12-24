# example-grpc-server

Tenon 的 gRPC 服务端示例：通过内置 gRPC 服务器发布 `@RpcService` 实现，并使用租约将自身注册到 **etcd**，供消费端动态发现。

> 请配合 [`example-grpc-api`](../example-grpc-api/README-zh.md)（共享契约）与 [`example-grpc-client`](../example-grpc-client/README-zh.md) 一起运行。

## 环境要求

- Java 17+（编译基线 `--release 17`）。
- Maven 3.8+。
- 本地 etcd v3 服务（默认 `http://127.0.0.1:2379`）。

本地启动 etcd：

```bash
etcd --data-dir /tmp/tenon-etcd \
  --listen-client-urls http://127.0.0.1:2379 \
  --advertise-client-urls http://127.0.0.1:2379
```

可用 `etcdctl --endpoints=http://127.0.0.1:2379 endpoint health` 检查健康状态。

## 目录结构

```text
src/main/java/com/example/grpc/
  server/GreeterImpl.java           @RpcService 实现类
  server/Main.java                  App.start(Main.class, args)
src/main/resources/
  config.yml                        rpc.grpc + rpc.etcd 配置
```

## 运行

在仓库根目录执行：

```bash
mvn clean package
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar
```

启动第二个实例以观察多实例轮询发现：

```bash
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar \
  --app.port=8083 --rpc.grpc.server-port=50052
```

查看 etcd 中已注册的服务：

```bash
etcdctl --endpoints=http://127.0.0.1:2379 get --prefix /tenon/rpc
```

## 配置说明

```yaml
rpc:
  grpc:
    server-enabled: true
    server-port: 50051
    advertise-host: 127.0.0.1   # 写入 etcd 的地址
    registry-enabled: true      # 将 @RpcService 实例注册到 ServiceRegistry
  etcd:
    enabled: true
    endpoints: [http://127.0.0.1:2379]
    prefix: /tenon/rpc
    ttl-seconds: 15             # 租约 TTL，后台自动续约
```

注册键格式为 `<prefix>/<service>/<host>:<port>`，值为实例 JSON 元数据。每个实例独占一个 etcd 租约并自动续约；应用退出时会删除键并撤销租约。

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
- [example-grpc-api](../example-grpc-api/README-zh.md)
- [example-grpc-client](../example-grpc-client/README-zh.md)
