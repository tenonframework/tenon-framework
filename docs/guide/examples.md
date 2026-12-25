# Example projects

Six runnable example modules cover the framework's main usage, plus a centralized regression suite; reading their source in order is recommended.

## example-mvc

`Main` lives in the `com.example.mvc` package, and `App.start(Main.class, args)` uses that package as the scan root.

| Path | Demonstrates |
| --- | --- |
| `controller/UserController.java` | All web capabilities: REST routes, `@PathParam`, `Context`/`Request`/`Response`, explicit body, `@UploadFile`, multiple files, `request.stream()`, CSV download, JSON body binding, `@Audit` |
| `service/UserService.java` / `AuditService.java` | Plain `@Component` and Guice injection |
| `interceptor/TimingInterceptor.java` | `beforeHandle` / `afterHandle` / `finalProcess`, `order()`, request attributes |
| `interceptor/AuthInterceptor.java` | Custom `matches()`, short-circuit with 401 |
| `aop/Audit.java` / `AuditAdvice.java` | Custom annotation + `AnnotationAdvice` |
| `model/User.java` | Simple POJO |

Key endpoints:

```text
GET    /users                 list
GET    /users/{id}            single + Context/Request/Response consistency
GET    /users/meta            explicit status/header/body
GET    /users/http            Request metadata
GET    /users/download        CSV download (non-ASCII filename + BOM + formula injection guard)
POST   /users/upload          @UploadFile single file
POST   /users/uploads         Request.files("documents") multiple files
GET    /users/secure          interceptor authentication
POST   /users/stream          repeatable request body reads
GET    /users/audited         custom AOP annotation
POST   /users                 JSON request body binding
```

## example-data-mybatis

| Path | Demonstrates |
| --- | --- |
| `mapper/UserMapper.java` + `mapper/db1/UserMapper.xml` | db1 pure XML |
| `mapper2/OrderMapper.java` + `mapper/db2/OrderMapper.xml` | db2 mixed annotation + XML (`findByUser` from XML) |
| `mapper3/ProductMapper.java` + `mapper/db3/ProductMapper.xml` | db3 MySQL pure XML |
| `service/*Service.java` | `@Transactional` and mapper injection |
| `controller/*Controller.java` | REST endpoints for all three datasources |
| `resources/config.yml` | Top-level `datasource` with three datasources |

## example-websocket

`Main` lives in `com.example.websocket`; the POM adds `tenon-web-websocket` (endpoints) and `tenon-web-static` (browser client). `config.yml` enables `web.websocket` with `check-starts-with: true` so two endpoint paths share the `/ws` handshake prefix.

| Path | Demonstrates |
| --- | --- |
| `endpoint/ChatEndpoint.java` | `@Component` endpoint on `/ws/chat`, `getPath()` routing, session attributes, injected `WebSocketSessionRegistry`, broadcast, text/binary/ping frames, full lifecycle |
| `endpoint/EchoEndpoint.java` | Plain `WebSocketHandler` on `/ws/echo`, registered without `@Component` |
| `config/WebSocketBeans.java` | `@Config` + `@Bean` programmatic endpoint registration (discovery by assignable bean type) |
| `controller/StatusController.java` | MVC route sharing the same Netty port, reading session counts from the registry |
| `resources/config.yml` | `web.websocket` and `web.static` sections |
| `resources/static/index.html` | Browser client served by `tenon-web-static` |

Endpoints and command examples:

```text
GET  http://localhost:8080/index.html     browser client (static resource)
GET  http://localhost:8080/api/status     MVC route returning session counts
WS   ws://localhost:8080/ws/chat          subprotocol "chat"; /name Alice, /count, broadcast
WS   ws://localhost:8080/ws/echo          text -> "echo:<text>", binary echo, ping -> pong
```

The `chat` endpoint replies with `welcome:`, `nickname:`, `online:`, `chat:`, `join:` and `leave:` text frames; opening two browser tabs on `/ws/chat` shows broadcasting immediately.

## example-grpc-api / example-grpc-server / example-grpc-client

A trio of gRPC examples using **etcd** as the service registry. `example-grpc-api` publishes the shared `@Remote` contract depended on by both provider and consumer; start a local etcd on `127.0.0.1:2379`, run the server (optionally multiple instances on different ports), then run the client to watch round-robin discovery and `RpcContext` metadata propagation in action.

| Path | Demonstrates |
| --- | --- |
| `example-grpc-api/src/main/java/com/example/grpc/api/Greeter.java` | Single `@Remote("example.Greeter")` contract shared by client and server via Maven dependency |
| `server/GreeterImpl.java` | `@RpcService` implementation exposing `greet`, `traceId`, `serverInfo` |
| `server/resources/config.yml` | `rpc.grpc.server-enabled`, `advertise-host`, `registry-enabled` and `rpc.etcd` lease settings |
| `client/GreeterController.java` | `GET /greeter?name=...` HTTP endpoint delegating to the RPC service |
| `client/GreeterConsumer.java` | Injects the `@Remote` proxy and propagates `X-Trace-Id` via `RpcContext.callWith(...)` |
| `client/resources/config.yml` | `rpc.grpc.discovery-enabled`, `rpc.etcd` endpoints and prefix |

See [RPC](/guide/rpc) and each example's README for commands and expected output.

## example-proto-api / example-proto-server / example-proto-client

A second trio of gRPC examples using **protobuf-generated stubs** compiled by `protobuf-maven-plugin` from `greeter.proto`. `example-proto-api` holds the `.proto` contract and generates `GreeterGrpc`; `example-proto-server` binds `GreeterProtoImpl` (a `@Component` extending `GreeterGrpc.GreeterImplBase`) on the same embedded gRPC server as envelope services; `example-proto-client` exposes `GET /proto-greeter?name=...` and calls the generated blocking stub via `GrpcTransport.stub(...)` with etcd discovery and `RpcContext` propagation.

| Path | Demonstrates |
| --- | --- |
| `example-proto-api/src/main/proto/greeter.proto` | `example.proto.Greeter` contract compiled by `protobuf-maven-plugin` |
| `server/GreeterProtoImpl.java` | `@Component` protobuf `BindableService` discovered by `GrpcServerLifecycle` |
| `client/ProtoGreeterConsumer.java` | `GrpcTransport.stub(SERVICE_NAME, GreeterGrpc::newBlockingStub)` with deadline and `RpcContext.callWith(...)` |
| `client/ProtoGreeterController.java` | `GET /proto-greeter?name=...` HTTP endpoint |

See [RPC](/guide/rpc#protobuf-proto-services) and each example's README for commands and expected output.

## example-test-case

Centralized regression tests sharing `src/test/resources/config.yml` (all config sections of the example applications merged). See [Testing](/guide/testing) for the coverage list.

## Running

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# With a local etcd running on 127.0.0.1:2379:
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0-SNAPSHOT-all.jar
curl 'http://localhost:8082/greeter?name=Tenon' -H 'X-Trace-Id: demo-trace-01'
java -jar examples/example-proto-server/target/example-proto-server-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-proto-client/target/example-proto-client-1.0.0-SNAPSHOT-all.jar
curl 'http://localhost:8084/proto-greeter?name=Tenon' -H 'X-Trace-Id: proto-trace-01'
```

```bash
curl http://localhost:8080/users
curl http://localhost:8080/users/download -o 用户列表.csv
# Open http://localhost:8080/index.html for the WebSocket example
curl http://localhost:8080/api/status
```

::: tip Starting from examples
Copy `example-mvc`'s `Main` + `config.yml` + one controller and you have the minimal runnable application; add extension modules to the POM as needed.
:::

## Next steps

- [Quick start](/guide/getting-started)
- [Testing](/guide/testing)
- [Architecture](/guide/architecture)
