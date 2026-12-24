# example-grpc-api

gRPC/etcd 示例的共享服务契约模块，发布带 `@Remote("example.Greeter")` 注解的 `com.example.grpc.api.Greeter` 接口，供 [`example-grpc-server`](../example-grpc-server/README-zh.md) 与 [`example-grpc-client`](../example-grpc-client/README-zh.md) 共同依赖，避免两边各自复制接口。

## 目录结构

```text
src/main/java/com/example/grpc/api/
  Greeter.java                      @Remote("example.Greeter") 服务契约
```

## 依赖

- `tenon-rpc`：提供 `@Remote` 与 RPC 消息类型。

本模块是普通库 jar（不打 fat jar，也没有 `config.yml`），服务端与消费端均声明：

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>example-grpc-api</artifactId>
    <version>${project.version}</version>
</dependency>
```

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
- [example-grpc-server](../example-grpc-server/README-zh.md)
- [example-grpc-client](../example-grpc-client/README-zh.md)
