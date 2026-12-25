# 示例工程导览

六个可运行示例模块覆盖了框架的主要用法，另有一个集中式回归测试工程，建议按顺序阅读源码。

## example-mvc

`Main` 在 `com.example.mvc` 包下，`App.start(Main.class, args)` 以该包为扫描根。

| 路径 | 演示内容 |
| --- | --- |
| `controller/UserController.java` | 全部 Web 能力：REST 路由、`@PathParam`、`Context`/`Request`/`Response`、显式 body、`@UploadFile`、多文件、`request.stream()`、CSV 下载、JSON body 绑定、`@Audit` |
| `service/UserService.java` / `AuditService.java` | 普通 `@Component` 与 Guice 注入 |
| `interceptor/TimingInterceptor.java` | `beforeHandle` / `afterHandle` / `finalProcess`、`order()`、请求属性 |
| `interceptor/AuthInterceptor.java` | 自定义 `matches()`、短路返回 401 |
| `aop/Audit.java` / `AuditAdvice.java` | 自定义注解 + `AnnotationAdvice` |
| `model/User.java` | 简单 POJO |

关键端点：

```text
GET    /users                 列表
GET    /users/{id}            单个 + Context/Request/Response 一致性
GET    /users/meta            显式 status/header/body
GET    /users/http            Request 元数据
GET    /users/download        CSV 下载（中文文件名 + BOM + 公式注入防护）
POST   /users/upload          @UploadFile 单文件
POST   /users/uploads         Request.files("documents") 多文件
GET    /users/secure          拦截器鉴权
POST   /users/stream          请求体可重复读
GET    /users/audited         自定义 AOP 注解
POST   /users                 JSON 请求体绑定
```

## example-data-mybatis

| 路径 | 演示内容 |
| --- | --- |
| `mapper/UserMapper.java` + `mapper/db1/UserMapper.xml` | db1 纯 XML |
| `mapper2/OrderMapper.java` + `mapper/db2/OrderMapper.xml` | db2 注解 + XML 混用（`findByUser` 来自 XML） |
| `mapper3/ProductMapper.java` + `mapper/db3/ProductMapper.xml` | db3 MySQL 纯 XML |
| `service/*Service.java` | `@Transactional` 与 Mapper 注入 |
| `controller/*Controller.java` | 暴露三个数据源的 REST 端点 |
| `resources/config.yml` | 顶层 `datasource` 三数据源配置 |

## example-websocket

`Main` 位于 `com.example.websocket` 包下；POM 增加 `tenon-web-websocket`（端点）与 `tenon-web-static`（浏览器客户端）。`config.yml` 开启 `web.websocket` 且设置 `check-starts-with: true`，使两个端点路径共用 `/ws` 握手前缀。

| 路径 | 演示内容 |
| --- | --- |
| `endpoint/ChatEndpoint.java` | `@Component` 端点 `/ws/chat`：`getPath()` 路径路由、会话属性、注入 `WebSocketSessionRegistry`、广播、文本/二进制/ping 帧、完整生命周期 |
| `endpoint/EchoEndpoint.java` | 普通 `WebSocketHandler` `/ws/echo`，不使用 `@Component` |
| `config/WebSocketBeans.java` | `@Config` + `@Bean` 编程式注册端点（按可赋值 bean 类型发现） |
| `controller/StatusController.java` | 与 WebSocket 共用同一 Netty 端口的 MVC 路由，读取注册表中的会话数 |
| `resources/config.yml` | `web.websocket` 与 `web.static` 配置节 |
| `resources/static/index.html` | 由 `tenon-web-static` 提供的浏览器客户端 |

端点与命令示例：

```text
GET  http://localhost:8080/index.html     浏览器客户端（静态资源）
GET  http://localhost:8080/api/status     MVC 路由，返回会话数
WS   ws://localhost:8080/ws/chat          子协议 "chat"；/name Alice、/count、广播
WS   ws://localhost:8080/ws/echo          文本 -> "echo:<text>"，二进制回显，ping -> pong
```

聊天端点会返回 `welcome:`、`nickname:`、`online:`、`chat:`、`join:`、`leave:` 文本帧；在 `/ws/chat` 上打开两个浏览器标签页即可看到广播效果。

## example-grpc-api / example-grpc-server / example-grpc-client

以 **etcd** 作为注册中心的 gRPC 服务注册/发现示例。`example-grpc-api` 发布共享 `@Remote` 契约，服务端与消费端共同依赖；先在本机 `127.0.0.1:2379` 启动 etcd，再启动服务端（可启动多个实例监听不同端口），最后运行消费端即可看到轮询发现与 `RpcContext` 元数据传播。

| 路径 | 演示内容 |
| --- | --- |
| `example-grpc-api/src/main/java/com/example/grpc/api/Greeter.java` | 通过 Maven 依赖共享的单一 `@Remote("example.Greeter")` 服务契约 |
| `server/GreeterImpl.java` | `@RpcService` 实现，提供 `greet`、`traceId`、`serverInfo` |
| `server/resources/config.yml` | `rpc.grpc.server-enabled`、`advertise-host`、`registry-enabled` 与 `rpc.etcd` 租约配置 |
| `client/GreeterController.java` | `GET /greeter?name=...` HTTP 接口，内部调用 RPC 服务 |
| `client/GreeterConsumer.java` | 注入 `@Remote` 代理，通过 `RpcContext.callWith(...)` 传播 `X-Trace-Id` |
| `client/resources/config.yml` | `rpc.grpc.discovery-enabled`、`rpc.etcd` 地址与前缀 |

启动命令与预期输出见 [RPC](/zh/guide/rpc) 及各示例 README。

## example-proto-api / example-proto-server / example-proto-client

第二组基于 **protobuf 生成 stub** 的 gRPC 示例，契约由 `protobuf-maven-plugin` 从 `greeter.proto` 编译生成。`example-proto-api` 存放 `.proto` 契约并生成 `GreeterGrpc`；`example-proto-server` 将 `GreeterProtoImpl`（继承 `GreeterGrpc.GreeterImplBase` 的 `@Component`）发布到与 JSON 信封服务相同的内置 gRPC 服务器；`example-proto-client` 提供 `GET /proto-greeter?name=...`，通过 `GrpcTransport.stub(...)` 使用生成的 blocking stub，结合 etcd 发现与 `RpcContext` 传播。

| 路径 | 演示内容 |
| --- | --- |
| `example-proto-api/src/main/proto/greeter.proto` | 由 `protobuf-maven-plugin` 编译的 `example.proto.Greeter` 契约 |
| `server/GreeterProtoImpl.java` | 由 `GrpcServerLifecycle` 发现的 `@Component` protobuf `BindableService` |
| `client/ProtoGreeterConsumer.java` | 带截止时间与 `RpcContext.callWith(...)` 的 `GrpcTransport.stub(SERVICE_NAME, GreeterGrpc::newBlockingStub)` |
| `client/ProtoGreeterController.java` | `GET /proto-greeter?name=...` HTTP 端点 |

命令与预期输出见 [RPC](/zh/guide/rpc#protobufproto-服务) 及各示例 README。

## example-test-case

集中式回归测试，共享 `src/test/resources/config.yml`（合并各示例应用的全部配置节）。覆盖清单见 [测试](/zh/guide/testing)。

## 运行方式

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# 本机启动 etcd（127.0.0.1:2379）后：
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
# WebSocket 示例请打开 http://localhost:8080/index.html
curl http://localhost:8080/api/status
```

::: tip 从示例起步
复制 `example-mvc` 的 `Main` + `config.yml` + 一个 Controller，就是最小可运行应用；需要哪个扩展再往 POM 里加对应模块即可。
:::

## 下一步

- [快速开始](/zh/guide/getting-started)
- [测试](/zh/guide/testing)
- [架构与模块](/zh/guide/architecture)
