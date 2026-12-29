# Architecture and modules

## Module overview

The project contains 31 Maven modules: 21 framework modules (including `tenon-app`), 9 example modules and 1 root aggregator POM.

### Framework modules

| Module | Package | Responsibility |
| --- | --- | --- |
| `tenon-core` | `org.tenonframework.core` | Resource loading, type conversion, logging adapter, utilities, `ThreadValue` |
| `tenon-log-logback` | `org.tenonframework.log` | Logback backend, YAML-driven levels and rolling appenders |
| `tenon-ioc` | `org.tenonframework.ioc` | Guice container: classpath scanning, bean definitions, scopes, lifecycle, conditional wiring |
| `tenon-context` | `org.tenonframework.context` | `AppContext`, environment, events, message source, JNDI template |
| `tenon-aop` | `org.tenonframework.aop` | Guice method interception: transactions, logging, roles, custom annotation aspects |
| `tenon-data` | `org.tenonframework.data` | Immutable paging / sorting / query result objects (`PageRequest`, `Paging`, `Page<T>`, `QueryResult<T>`) |
| `tenon-data-mybatis` | `org.tenonframework.data.mybatis` | HikariCP datasources, `SqlSessionFactory`, mapper beans, transaction management |
| `tenon-rpc` | `org.tenonframework.rpc` | Transport-neutral remote proxy, timeout, retry, `ThreadValue` metadata propagation and `ServiceRegistry` SPI |
| `tenon-rpc-grpc` | `org.tenonframework.rpc.grpc` | gRPC Netty transport and embedded gRPC server (`@RpcService`) |
| `tenon-rpc-registry-etcd` | `org.tenonframework.rpc.registry.etcd` | etcd v3 service registry with lease keep-alive, watch and cache |
| `tenon-web` | `org.tenonframework.web` | Container-neutral JAX-RS style MVC: routing, Request/Response/Context, serialization, validation |
| `tenon-server` | `org.tenonframework.server` | Server SPI (`Server`, `ServerProvider`, `ServerFactory`, `HttpExchange`), shared `AbstractServer` lifecycle and `RequestDispatcher` |
| `tenon-server-undertow` | `org.tenonframework.server.undertow` | Undertow 2.4 core / 2.3 servlet provider (XNIO blocking handler) |
| `tenon-server-tomcat` | `org.tenonframework.server.tomcat` | Embedded Tomcat 11 provider (Jakarta Servlet async bridge) |
| `tenon-web-cors` | `org.tenonframework.web.cors` | CORS preflight and response header injection (leading `RequestFilter`) |
| `tenon-web-i18n` | `org.tenonframework.web.i18n` | YAML message bundles and per-request Locale resolution |
| `tenon-web-validator` | `org.tenonframework.web.validator` | JSR-303 controller argument validation with i18n messages |
| `tenon-web-static` | `org.tenonframework.web.staticres` | Classpath / filesystem static resource mapping |
| `tenon-web-security-shiro` | `org.tenonframework.web.shiro` | Apache Shiro 3 authentication / authorization with YAML filter chains |
| `tenon-doc-swagger` | `org.tenonframework.doc.swagger` | OpenAPI 3.1 documentation generation from JAX-RS routes and Swagger annotations |
| `tenon-doc-swagger-ui` | `org.tenonframework.doc.swagger.ui` | Embedded Swagger UI (WebJar) for interactive API debugging |
| `tenon-test` | `org.tenonframework.test` | JUnit 5 / TestNG integration, `@Stub`, HTTP test server |
| `tenon-app` | `org.tenonframework.app` | Bootstrap facade: read `config.yml` and start the server |
| `tenon-plugin` | `org.tenonframework.plugin` | Runtime plugin framework: isolated `PluginClassLoader`, lifecycle, unload cleanups and leak reports |

### Example modules

| Module | Responsibility |
| --- | --- |
| `example-mvc` | MVC example: controllers, services, interceptors, upload, download, custom AOP annotation |
| `example-data-mybatis` | MyBatis example: db1/db2 H2 + db3 MySQL, XML and annotation SQL mixed |
| `example-grpc-api` | Shared `@Remote("example.Greeter")` contract depended on by both gRPC examples |
| `example-grpc-server` | gRPC provider example registering itself in etcd with a lease |
| `example-grpc-client` | gRPC consumer example discovering providers via etcd with `RpcContext` propagation |
| `example-test-case` | Centralized regression tests sharing one `config.yml` |

## Dependency direction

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
                    │                 ├── tenon-web-validator (depends on i18n)
                    │                 ├── tenon-web-security-shiro
                    │                 ├── tenon-doc-swagger
                    │                 ├── tenon-doc-swagger-ui (depends on tenon-doc-swagger)
                                      │
              tenon-server (depends on tenon-web, tenon-context)
                    ├── tenon-server-undertow
                    └── tenon-server-tomcat
                    │
              tenon-app (depends on tenon-server + one provider + other framework modules)
                    │
              tenon-test (depends on context / web / app)
                    │
              examples/*
```

`tenon-data-mybatis` depends on `tenon-aop` (transaction management) and `tenon-core`; `tenon-rpc` depends on `tenon-ioc`, `tenon-rpc-grpc` depends on `tenon-rpc` + `tenon-context`, and `tenon-rpc-registry-etcd` depends on `tenon-rpc` + jetcd. All optional integration modules (AOP, MyBatis, RPC, gRPC, etcd registry, CORS, i18n, Validator, Static, Shiro) self-register through the `TenonModuleProvider` SPI — see [Extension overview](/guide/extensions/) and [RPC](/guide/rpc).

::: tip POM hygiene
`tenon-web` already brings in `core` and `ioc` transitively, so extension module POMs must not declare those two again.
:::

## Layer responsibilities

### Bootstrap layer (`tenon-app`)

`App.start(Class, String[])` is the single entry point:

1. `ConfigLoader.load()` / `loadProperties()` / `loadLogging()` read `config.yml`;
2. `StandardEnvironment` holds the resolved properties (placeholders and external overrides included);
3. `discoverModuleProviders()` uses `ServiceLoader<TenonModuleProvider>`, sorted by `order()`, to assemble Guice modules;
4. Build `DefaultAppContext` (`ConfigurableAppContext`), `refresh()` once;
5. Configure Logback, call `ServerFactory.create(ServerOptions)` to construct the selected server provider, register the JVM shutdown hook;
6. Return the read-only `AppContext` to the caller.

### Container layer (`tenon-ioc` / `tenon-context`)

`ClassPathScanner` handles both directories and resources inside jars; `TenonModule` binds scanned classes, factory methods and condition results into Guice; `TenonTypeListener` handles `@PostConstruct` / `@PreDestroy` lifecycle callbacks. The public read-only interface is `AppContext extends BeanFactory, MessageSource`.

### Web layer (`tenon-web`, `tenon-server`, `tenon-server-*`)

`tenon-web` compiles routes, arguments, interceptors and filters into a container-neutral pipeline; `tenon-server` adds the shared `AbstractServer` lifecycle and `RequestDispatcher`. The selected provider adapts its native container to `HttpExchange`: Undertow bridges XNIO worker threads and Tomcat bridges servlet threads to the same `RequestDispatcher`, executing filters and controllers directly on the container worker thread inside `ThreadValue.runInScope()`. See [Pluggable server SPI](/guide/web/server).

### Request-level state (`tenon-core`)

All framework-owned request state uses `ThreadValue<T>`: a reflective `ScopedValue` on Java 25, falling back to `ThreadLocal` on Java 17–24. See [Scoped values: ThreadValue](/guide/thread-value).

## Key design constraints

| Constraint | Detail |
| --- | --- |
| No bytecode enhancement | AOP is Guice method interception; no `-javaagent` or AspectJ |
| Compiled with `--release 17` | Even though source reflects into JDK 25 `ScopedValue`, the artifact is Java 17 bytecode |
| `jakarta.*` namespace | JAX-RS 4.0 and Bean Validation 3.0 both use jakarta |
| Read-only public contract | `AppContext` / `BeanFactory` do not expose `close()`, so business code cannot tear down the container |

## Next steps

- [Configuration](/guide/configuration)
- [IOC and DI](/guide/ioc)
- [Application context](/guide/app-context)
