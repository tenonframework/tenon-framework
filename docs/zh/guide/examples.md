# 示例工程导览

多个可运行示例模块覆盖了框架的主要用法，另有一个集中式回归测试工程，建议按顺序阅读源码。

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

## example-maven-plugin

`tenon-maven-plugin` 打包插件的可运行示例：默认 external 布局（可执行 jar 与同级 `lib/` 目录），
`-Dtenon.layout=layered` 可切换为 layered 布局并生成 `target/tenon-layers/` Docker 缓存分层。

| 路径 | 演示内容 |
| --- | --- |
| `pom.xml` | `repackage` 配置及带注释的可选参数 |
| `Main.java` / `controller/BuildInfoController.java` | `GET /api/hello` 与 `GET /api/build-info`，返回当前布局、`Start-Class`、类加载器与可执行归档中的依赖列表 |
| `index.html` | 由 `tenon-web-static` 在 `/index.html` 提供的静态打包信息页 |
| `README.md` / `README-zh.md` | 两种布局的构建、运行与 Docker 命令 |

完整参数说明见[构建与运行](/zh/guide/build)，运行期插件见 [example-plugin](#example-plugin)
与[运行时插件](/zh/guide/plugins)，操作步骤见示例 README。

## example-plugin

`tenon-plugin` 的可运行示例：宿主通过 `PluginManager` 管理独立插件 jar，每个 jar 由独立的
`PluginClassLoader` 加载，示例插件把 JAX-RS 控制器注册为动态路由。监听 `8088` 端口，并在
`/index.html` 提供插件控制台。

| 路径 | 演示内容 |
| --- | --- |
| `pom.xml` | 依赖 `tenon-app` + `tenon-plugin`；默认 `layered`，可用 `-Dtenon.layout=external` 切换；`plugins/build.sh` 自动适配两种布局 |
| `src/main/java/com/example/pluginhost/GreeterApi.java` | 宿主 API 接口；插件通过 parent-first 共享同一份接口类型 |
| `src/main/java/com/example/pluginhost/controller/PluginController.java` | 基于 `PluginManager` 的管理接口：列表、`POST /api/plugins/load`、`POST /api/plugins/{id}/unload`（返回泄漏报告）、`POST /api/plugins/{id}/reload`、`GET /api/plugins/{id}/greet` |
| `src/main/resources/config.yml` | 顶格 `plugin` 段（`dir`、`auto-start`、`unload-timeout`） |
| `src/main/resources/static/index.html` | 由 `tenon-web-static` 在 `/index.html` 提供的插件控制台 |
| `plugins/` | 独立示例插件：`GreeterPlugin` 实现 `Plugin` 与 `GreeterApi`，并注册动态控制器 `/api/plugin/greeter/greet`；`build.sh` 用 `javac` + `jar` 打包并写入插件 manifest |
| `README.md` / `README-zh.md` | 构建、运行与加载/调用/卸载/重载命令 |

框架细节见[运行时插件](/zh/guide/plugins)，操作步骤见示例 README。

## example-swagger

基于 `tenon-doc-swagger` 与[内嵌 Swagger UI](/zh/guide/extensions/swagger-ui) 的 [OpenAPI 3.1](/zh/guide/extensions/swagger) 示例，通过图书管理接口暴露 `GET /v3/api-docs`，在 `/swagger-ui/` 提供在线接口调试，并提供 `/index.html` 本地浏览页。

| 路径 | 演示内容 |
| --- | --- |
| `controller/BookController.java` | `@Tag`、`@Operation`、`@Parameter`、`@RequestBody`、`@ApiResponses`、`@UploadFile`、`deprecated` 与 `hidden` 操作 |
| `controller/InternalController.java` | 通过 `doc.swagger.exclude-paths` 从文档中排除的接口 |
| `model/*.java` | `@Schema` 约束、嵌套对象、枚举、集合、`readOnly` / `hidden`、`components.schemas` 的 `$ref` |
| `OpenApiMetadata.java` | `@OpenAPIDefinition` 提供 `externalDocs` 与标签 |
| `resources/config.yml` | 完整的 `doc.swagger.*` 与 `doc.swagger-ui.*` 配置（元信息、服务器、路径过滤、标签、安全方案、JSON/YAML 格式、UI 选项） |
| `resources/static/index.html` | 零外部依赖、直接读取 `/v3/api-docs` 的本地浏览页 |

运行命令与接口清单见 [example-swagger/README-zh.md](https://github.com/tenonframework/tenon-framework/blob/main/examples/example-swagger/README-zh.md)。

## example-test-case

集中式回归测试，共享 `src/test/resources/config.yml`（合并各示例应用的全部配置节）。覆盖清单见 [测试](/zh/guide/testing)。

## tenon-admin（前后端实战项目）

基于 Tenon Framework 构建的独立前后端后台管理项目：[github.com/tenonframework/tenon-admin](https://github.com/tenonframework/tenon-admin)。它将原有 Shiro 项目迁移到 Tenon + Vue 3，适合作为 Web、CORS、i18n、Shiro 与 MyBatis 等扩展在真实应用中组合使用的端到端参考。

| 部分 | 技术栈 |
| --- | --- |
| `backend/` | Tenon Framework、Apache Shiro 3、MyBatis、HikariCP、MySQL / H2 |
| `frontend/` | Vue 3、TypeScript、Vite、Pinia、vue-router、shadcn-vue、vue-i18n |

亮点：基于数据库的 RBAC、由 `sys_resources` 动态生成 Shiro URL 过滤链、方法级 `PermissionGuard` 与前端按钮级权限控制、树形角色授权、中英双语（默认英文），以及 MySQL / H2 双数据库配置（`-Dapp.env=h2` 可零配置启动）。

快速启动（先在本仓库执行 `mvn clean install` 安装 Tenon 构件到本地仓库）：

```bash
git clone https://github.com/tenonframework/tenon-admin.git && cd tenon-admin
cd backend && mvn clean package -DskipTests
java -Dapp.env=h2 -jar target/tenon-admin-*.jar   # 或导入 schema-mysql.sql 后去掉 -Dapp.env=h2
cd ../frontend && pnpm install && pnpm dev
```

默认账号：`root / 123456`（全部权限）与 `admin / 123456`。数据库初始化、配置项与完整 API 清单见 [tenon-admin README](https://github.com/tenonframework/tenon-admin)。

## 运行方式

```bash
mvn clean package
java -jar examples/example-mvc/target/example-mvc-1.1.0.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.1.0.jar
# 本机启动 etcd（127.0.0.1:2379）后：
java -jar examples/example-grpc-server/target/example-grpc-server-1.1.0.jar
java -jar examples/example-grpc-client/target/example-grpc-client-1.1.0.jar
curl 'http://localhost:8082/greeter?name=Tenon' -H 'X-Trace-Id: demo-trace-01'
java -jar examples/example-proto-server/target/example-proto-server-1.1.0.jar
java -jar examples/example-proto-client/target/example-proto-client-1.1.0.jar
curl 'http://localhost:8084/proto-greeter?name=Tenon' -H 'X-Trace-Id: proto-trace-01'
java -jar examples/example-swagger/target/example-swagger-1.1.0.jar
curl http://localhost:8086/v3/api-docs
# 打开 http://localhost:8086/swagger-ui/ 使用 Try it out 在线调试
```

```bash
curl http://localhost:8080/users
curl http://localhost:8080/users/download -o 用户列表.csv
curl http://localhost:8080/api/status
```

::: tip 从示例起步
复制 `example-mvc` 的 `Main` + `config.yml` + 一个 Controller，就是最小可运行应用；需要哪个扩展再往 POM 里加对应模块即可。
:::

## 下一步

- [快速开始](/zh/guide/getting-started)
- [测试](/zh/guide/testing)
- [架构与模块](/zh/guide/architecture)
