# Example projects

Runnable example modules cover the framework's main usage, plus a centralized regression suite; reading their source in order is recommended.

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

## example-maven-plugin

A runnable demonstration of `tenon-maven-plugin` packaging: the external layout (default in this
example) that writes the executable jar plus a sibling `lib/` directory, and the layered layout
(`-Dtenon.layout=layered`) with `target/tenon-layers/` Docker cache layers.

| Path | Demonstrates |
| --- | --- |
| `pom.xml` | `repackage` configuration with documented optional parameters |
| `Main.java` / `controller/BuildInfoController.java` | `GET /api/hello` and `GET /api/build-info`, reporting the active layout, `Start-Class`, class loader and dependency list from the executable archive |
| `resources/static/index.html` | Static packaging inspector page served by `tenon-web-static` at `/index.html` |
| `README.md` / `README-zh.md` | Build, run and Docker commands for both layouts |

See [Build and run](/guide/build#external-dependency-layout) for the full option reference and
the example README for the walkthrough. For runtime plugins, see [example-plugin](#example-plugin)
and the [Runtime plugins](/guide/plugins) guide.

## example-plugin

A runnable demonstration of `tenon-plugin`: the host manages standalone plugin jars through
`PluginManager`, each loaded in its own `PluginClassLoader`, and the sample plugin contributes a
JAX-RS controller as a dynamic route. Listens on port `8088` and serves a plugin console at
`/index.html`.

| Path | Demonstrates |
| --- | --- |
| `pom.xml` | `tenon-app` + `tenon-plugin` dependencies; default `layered` layout, switchable with `-Dtenon.layout=external`; `plugins/build.sh` adapts to both |
| `src/main/java/com/example/pluginhost/GreeterApi.java` | Host API interface shared with plugins through parent-first loading |
| `src/main/java/com/example/pluginhost/controller/PluginController.java` | `PluginManager` endpoints: list, `POST /api/plugins/load`, `POST /api/plugins/{id}/unload` (leak report), `POST /api/plugins/{id}/reload`, `GET /api/plugins/{id}/greet` |
| `src/main/resources/config.yml` | Top-level `plugin` section (`dir`, `auto-start`, `unload-timeout`) |
| `src/main/resources/static/index.html` | Plugin console served by `tenon-web-static` at `/index.html` |
| `plugins/` | Standalone sample plugin: `GreeterPlugin` implements `Plugin` and `GreeterApi` and registers the dynamic controller `/api/plugin/greeter/greet`; `build.sh` packages it with `javac` + `jar` and plugin manifest attributes |
| `README.md` / `README-zh.md` | Build, run, load / invoke / unload / reload commands |

See [Runtime plugins](/guide/plugins) for the framework details and the example README for the
walkthrough.

## example-swagger

An [OpenAPI 3.1](/guide/extensions/swagger) example using `tenon-doc-swagger` and
[embedded Swagger UI](/guide/extensions/swagger-ui). It exposes `GET /v3/api-docs` from a book
catalog API, embeds Swagger UI at `/swagger-ui/` for interactive debugging, and ships a local
viewer at `/index.html`.

| Path | Demonstrates |
| --- | --- |
| `controller/BookController.java` | `@Tag`, `@Operation`, `@Parameter`, `@RequestBody`, `@ApiResponses`, `@UploadFile`, `deprecated` and `hidden` operations |
| `controller/InternalController.java` | Endpoint excluded from the document via `doc.swagger.exclude-paths` |
| `model/*.java` | `@Schema` constraints, nested objects, enums, collections, `readOnly` / `hidden`, `components.schemas` `$ref` |
| `OpenApiMetadata.java` | `@OpenAPIDefinition` supplying `externalDocs` and tags |
| `resources/config.yml` | Full `doc.swagger.*` and `doc.swagger-ui.*` configuration (metadata, servers, path filters, tags, security schemes, JSON/YAML format, UI options) |
| `resources/static/index.html` | Zero-dependency local viewer fetching `/v3/api-docs` |

See [example-swagger/README.md](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README.md)
for commands and the annotated endpoint list.

## example-test-case

Centralized regression tests sharing `src/test/resources/config.yml` (all config sections of the example applications merged). See [Testing](/guide/testing) for the coverage list.

## tenon-admin (full-stack application)

A separate full-stack administration console built on Tenon Framework: [github.com/tenonframework/tenon-admin](https://github.com/tenonframework/tenon-admin). It migrates a legacy Shiro project onto Tenon + Vue 3 and serves as an end-to-end reference for combining the web, CORS, i18n, Shiro and MyBatis extensions in a real application.

| Side | Stack |
| --- | --- |
| `backend/` | Tenon Framework, Apache Shiro 3, MyBatis, HikariCP, MySQL / H2 |
| `frontend/` | Vue 3, TypeScript, Vite, Pinia, vue-router, shadcn-vue, vue-i18n |

Highlights: database-driven RBAC, dynamic Shiro URL filter chains generated from `sys_resources`, method-level `PermissionGuard` plus frontend button-level permission checks, tree-based role authorization, bilingual i18n (English by default), and dual MySQL / H2 profiles (`-Dapp.env=h2` for zero-setup startup).

Quick start (after installing Tenon artifacts locally via `mvn clean install` in this repo):

```bash
git clone https://github.com/tenonframework/tenon-admin.git && cd tenon-admin
cd backend && mvn clean package -DskipTests
java -Dapp.env=h2 -jar target/tenon-admin-*.jar   # or load schema-mysql.sql and omit -Dapp.env=h2
cd ../frontend && pnpm install && pnpm dev
```

Default accounts: `root / 123456` (all permissions) and `admin / 123456`. See the [tenon-admin README](https://github.com/tenonframework/tenon-admin) for database setup, configuration and the full API list.

## Running

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.0.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0.jar
# With a local etcd running on 127.0.0.1:2379:
java -jar examples/example-grpc-server/target/example-grpc-server-1.0.0.jar
java -jar examples/example-grpc-client/target/example-grpc-client-1.0.0.jar
curl 'http://localhost:8082/greeter?name=Tenon' -H 'X-Trace-Id: demo-trace-01'
java -jar examples/example-proto-server/target/example-proto-server-1.0.0.jar
java -jar examples/example-proto-client/target/example-proto-client-1.0.0.jar
curl 'http://localhost:8084/proto-greeter?name=Tenon' -H 'X-Trace-Id: proto-trace-01'
java -jar examples/example-swagger/target/example-swagger-1.0.0.jar
curl http://localhost:8086/v3/api-docs
# Open http://localhost:8086/swagger-ui/ for interactive "Try it out" debugging
```

```bash
curl http://localhost:8080/users
curl http://localhost:8080/users/download -o 用户列表.csv
curl http://localhost:8080/api/status
```

::: tip Starting from examples
Copy `example-mvc`'s `Main` + `config.yml` + one controller and you have the minimal runnable application; add extension modules to the POM as needed.
:::

## Next steps

- [Quick start](/guide/getting-started)
- [Testing](/guide/testing)
- [Architecture](/guide/architecture)
