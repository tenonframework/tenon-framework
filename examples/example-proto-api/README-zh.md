# example-proto-api

protobuf gRPC 示例的共享契约。`greeter.proto` 在 `generate-sources` 阶段由 `protobuf-maven-plugin`（`protoc` 3.25.9 与 `protoc-gen-grpc-java` 1.86.0）编译，在 `target/generated-sources/protobuf` 下生成消息类与 `GreeterGrpc` stub。

> 请配合 [`example-proto-server`](../example-proto-server/README-zh.md) 与 [`example-proto-client`](../example-proto-client/README-zh.md) 一起运行。

## 契约

```proto
package example.proto;

service Greeter {
  rpc SayHello (HelloRequest) returns (HelloReply);
}
```

服务全限定名为 `example.proto.Greeter`，同时也是注册到 etcd 的服务名以及客户端 `GrpcTransport.stub(...)` 使用的名称。

## Maven 插件配置

```xml
<extension>
  <groupId>kr.motd.maven</groupId>
  <artifactId>os-maven-plugin</artifactId>
  <version>1.7.1</version>
</extension>
<plugin>
  <groupId>org.xolstice.maven.plugins</groupId>
  <artifactId>protobuf-maven-plugin</artifactId>
  <configuration>
    <protocArtifact>com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}</protocArtifact>
    <pluginId>grpc-java</pluginId>
    <pluginArtifact>io.grpc:protoc-gen-grpc-java:${grpc.version}:exe:${os.detected.classifier}</pluginArtifact>
  </configuration>
  <executions>
    <execution>
      <goals><goal>compile</goal><goal>compile-custom</goal></goals>
    </execution>
  </executions>
</plugin>
```

`os-maven-plugin` 提供 `${os.detected.classifier}`，使 Maven 按当前操作系统下载对应的 `protoc` 与 `protoc-gen-grpc-java` 可执行文件；首次构建需要联网，CI 建议缓存 `~/.m2/repository`。

## 相关文档

- [RPC](../../docs/zh/guide/rpc.md)
- [示例项目](../../docs/zh/guide/examples.md)
