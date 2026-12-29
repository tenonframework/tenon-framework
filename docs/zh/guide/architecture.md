# 架构与模块

## 模块全景

工程包含 31 个 Maven 模块：21 个框架模块（含 `tenon-app`）、9 个示例模块和 1 个根聚合 POM。

### 框架模块

| 模块 | 包 | 职责 |
| --- | --- | --- |
| `tenon-core` | `org.tenonframework.core` | 资源加载、类型转换、日志适配、工具类、`ThreadValue` |
| `tenon-log-logback` | `org.tenonframework.log` | Logback 后端，YAML 驱动的级别与滚动 appender |
| `tenon-ioc` | `org.tenonframework.ioc` | Guice 容器：类路径扫描、Bean 定义、作用域、生命周期、条件装配 |
| `tenon-context` | `org.tenonframework.context` | `AppContext`、环境、事件、消息源、JNDI 模板 |
| `tenon-aop` | `org.tenonframework.aop` | Guice 方法拦截：事务、日志、角色、自定义注解切面 |
| `tenon-data` | `org.tenonframework.data` | 不可变分页 / 排序 / 查询结果对象（`PageRequest`、`Paging`、`Page<T>`、`QueryResult<T>`） |
| `tenon-data-mybatis` | `org.tenonframework.data.mybatis` | HikariCP 数据源、`SqlSessionFactory`、Mapper Bean、事务管理 |
| `tenon-rpc` | `org.tenonframework.rpc` | 传输无关的远程代理、超时、重试、`ThreadValue` 元数据传播与 `ServiceRegistry` SPI |
| `tenon-rpc-grpc` | `org.tenonframework.rpc.grpc` | gRPC Netty 传输与内嵌 gRPC 服务端（`@RpcService`） |
| `tenon-rpc-registry-etcd` | `org.tenonframework.rpc.registry.etcd` | etcd v3 服务注册中心：租约保活、Watch 与本地缓存 |
| `tenon-web` | `org.tenonframework.web` | 容器无关的 JAX-RS 风格 MVC：路由、Request/Response/Context、序列化、校验 |
| `tenon-server` | `org.tenonframework.server` | 服务端 SPI（`Server`、`ServerProvider`、`ServerFactory`、`HttpExchange`）、共享 `AbstractServer` 生命周期与 `RequestDispatcher` |
| `tenon-server-undertow` | `org.tenonframework.server.undertow` | Undertow 2.4 core / 2.3 servlet provider（XNIO blocking handler） |
| `tenon-server-tomcat` | `org.tenonframework.server.tomcat` | 内嵌 Tomcat 11 provider（Jakarta Servlet 异步桥接） |
| `tenon-web-cors` | `org.tenonframework.web.cors` | CORS 预检与响应头注入（前置 `RequestFilter`） |
| `tenon-web-i18n` | `org.tenonframework.web.i18n` | YAML 消息包与按请求解析 Locale |
| `tenon-web-validator` | `org.tenonframework.web.validator` | JSR-303 控制器参数校验，消息接入 i18n |
| `tenon-web-static` | `org.tenonframework.web.staticres` | classpath / 文件系统静态资源映射 |
| `tenon-web-security-shiro` | `org.tenonframework.web.shiro` | Apache Shiro 3 认证授权与 YAML 过滤链 |
| `tenon-doc-swagger` | `org.tenonframework.doc.swagger` | 基于 JAX-RS 路由与 Swagger 注解生成 OpenAPI 3.1 文档 |
| `tenon-doc-swagger-ui` | `org.tenonframework.doc.swagger.ui` | 内嵌 Swagger UI（WebJar），支持在线接口调试 |
| `tenon-test` | `org.tenonframework.test` | JUnit 5 / TestNG 集成、`@Stub`、HTTP 测试服务器 |
| `tenon-app` | `org.tenonframework.app` | 启动门面：读取 `config.yml` 并启动服务器 |
| `tenon-plugin` | `org.tenonframework.plugin` | 运行时插件框架：独立 `PluginClassLoader`、生命周期、卸载清理与泄漏报告 |

### 示例模块

| 模块 | 职责 |
| --- | --- |
| `example-mvc` | MVC 示例：Controller、Service、拦截器、上传、下载、自定义 AOP 注解 |
| `example-data-mybatis` | MyBatis 示例：db1/db2 H2 + db3 MySQL，XML 与注解 SQL 混用 |
| `example-grpc-api` | 共享 `@Remote("example.Greeter")` 契约，供两个 gRPC 示例共同依赖 |
| `example-grpc-server` | gRPC 服务端示例：通过租约将自身注册到 etcd |
| `example-grpc-client` | gRPC 消费端示例：从 etcd 发现服务并传播 `RpcContext` |
| `example-test-case` | 集中式回归测试，共享一份 `config.yml` |

## 依赖方向

```text
tenon-core
  ├── tenon-log-logback
  └── tenon-ioc
        └── tenon-context
              ├── tenon-aop ──────────┐
              ├── tenon-rpc ──────────┼── tenon-rpc-grpc ── tenon-rpc-registry-etcd
              └── tenon-web ◄─────────┼── tenon-web-cors
                    │                 ├── tenon-web-i18n
                    │                 ├── tenon-web-static
                    │                 ├── tenon-web-validator (依赖 i18n)
                    │                 ├── tenon-web-security-shiro
                    │                 ├── tenon-doc-swagger
                    │                 ├── tenon-doc-swagger-ui (依赖 tenon-doc-swagger)
                    │
              tenon-server (依赖 tenon-web、tenon-context)
                    ├── tenon-server-undertow
                    └── tenon-server-tomcat
                    │
              tenon-app (依赖 tenon-server + 一个 provider + 其他框架模块)
                    │
              tenon-test (依赖 context / web / app)
                    │
              examples/*
```

`tenon-data-mybatis` 依赖 `tenon-aop`（事务管理）与 `tenon-core`；`tenon-rpc` 依赖 `tenon-ioc`，`tenon-rpc-grpc` 依赖 `tenon-rpc` 与 `tenon-context`，`tenon-rpc-registry-etcd` 依赖 `tenon-rpc` 与 jetcd。可选集成模块（AOP、MyBatis、RPC、gRPC、etcd 注册中心、CORS、i18n、Validator、Static、Shiro）都通过 `TenonModuleProvider` SPI 自注册，详见 [扩展机制总览](/zh/guide/extensions/) 与 [远程调用](/zh/guide/rpc)。

::: tip POM 优化
`tenon-web` 已传递依赖 `core` 与 `ioc`，扩展模块 POM 不应再重复声明这两个依赖。
:::

## 分层职责

### 启动层（`tenon-app`）

`App.start(Class, String[])` 是唯一入口：

1. `ConfigLoader.load()` / `loadProperties()` / `loadLogging()` 读取 `config.yml`；
2. 用 `StandardEnvironment` 承载解析后的属性（含占位符与外部覆盖）；
3. `discoverModuleProviders()` 通过 `ServiceLoader<TenonModuleProvider>` 按 `order()` 排序装配 Guice 模块；
4. 构造 `DefaultAppContext`（`ConfigurableAppContext`），`refresh()` 一次；
5. 配置 Logback，通过 `ServerFactory.create(ServerOptions)` 构造所选服务端 provider，注册 JVM shutdown hook；
6. 返回只读 `AppContext` 给调用方。

### 容器层（`tenon-ioc` / `tenon-context`）

`ClassPathScanner` 同时支持目录与 jar 内的资源；`TenonModule` 把扫描到的类、工厂方法、条件判定结果绑定进 Guice；`TenonTypeListener` 负责 `@PostConstruct` / `@PreDestroy` 生命周期。对外只读接口是 `AppContext extends BeanFactory, MessageSource`。

### Web 层（`tenon-web`、`tenon-server`、`tenon-server-*`）

`tenon-web` 把路由、参数绑定、拦截器与过滤器编译成容器无关管线；`tenon-server` 提供共享的 `AbstractServer` 生命周期与 `RequestDispatcher`。所选 provider 将原生容器适配到 `HttpExchange`：Undertow 将 XNIO worker 线程、Tomcat 将 Servlet 线程桥接到同一个 `RequestDispatcher`，过滤器与控制器直接在容器工作线程上通过 `ThreadValue.runInScope()` 执行。详见[可插拔服务端 SPI](/zh/guide/web/server)。

### 请求级状态（`tenon-core`）

所有框架持有的请求状态统一用 `ThreadValue<T>`：Java 25 反射创建 `ScopedValue`，Java 17–24 降级 `ThreadLocal`。详见 [作用域值 ThreadValue](/zh/guide/thread-value)。

## 关键设计约束

| 约束 | 说明 |
| --- | --- |
| 无字节码增强 | AOP 是 Guice 方法拦截，不需要 `-javaagent` 或 AspectJ |
| `--release 17` 编译 | 即使源码用反射调用 JDK 25 `ScopedValue`，产物仍是 Java 17 字节码 |
| `jakarta.*` 命名空间 | JAX-RS 4.0、Bean Validation 3.0 全部使用 jakarta |
| 只读对外契约 | `AppContext` / `BeanFactory` 不暴露 `close()`，防止业务代码拆容器 |

## 下一步

- [配置体系](/zh/guide/configuration)
- [IOC 与依赖注入](/zh/guide/ioc)
- [应用上下文](/zh/guide/app-context)
