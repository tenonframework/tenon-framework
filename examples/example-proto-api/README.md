# example-proto-api

Shared protobuf contract for the protobuf gRPC examples. The `greeter.proto` file is compiled during `generate-sources` by `protobuf-maven-plugin` (with `protoc` 3.25.9 and `protoc-gen-grpc-java` 1.86.0), producing message classes and `GreeterGrpc` stubs in `target/generated-sources/protobuf`.

> Pair this module with [`example-proto-server`](../example-proto-server/README.md) and [`example-proto-client`](../example-proto-client/README.md).

## Contract

```proto
package example.proto;

service Greeter {
  rpc SayHello (HelloRequest) returns (HelloReply);
}
```

The fully qualified service name is `example.proto.Greeter`, which is also the name registered in etcd and used by `GrpcTransport.stub(...)` on the client.

## Maven plugin setup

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

`os-maven-plugin` supplies `${os.detected.classifier}` so Maven resolves the correct `protoc` and `protoc-gen-grpc-java` binaries for the host OS. The first build downloads those binaries; CI should cache `~/.m2/repository`.

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
