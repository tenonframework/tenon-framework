# example-grpc-api

Shared remote contract module for the gRPC/etcd examples. It publishes `com.example.grpc.api.Greeter` annotated with `@Remote("example.Greeter")`, so [`example-grpc-server`](../example-grpc-server/README.md) and [`example-grpc-client`](../example-grpc-client/README.md) depend on one single source of truth instead of duplicating the interface.

## Layout

```text
src/main/java/com/example/grpc/api/
  Greeter.java                      @Remote("example.Greeter") service contract
```

## Dependencies

- `tenon-rpc` — provides `@Remote` and the RPC message types.

This module is a plain library jar (no fat jar, no `config.yml`); both consumer and provider declare:

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>example-grpc-api</artifactId>
    <version>${project.version}</version>
</dependency>
```

## Related docs

- [RPC](../../docs/guide/rpc.md)
- [Example projects](../../docs/guide/examples.md)
- [example-grpc-server](../example-grpc-server/README.md)
- [example-grpc-client](../example-grpc-client/README.md)
