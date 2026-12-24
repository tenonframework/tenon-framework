# Architecture and modules

## Module overview

The project contains 21 Maven modules: 16 framework modules (including `tenon-app`), 4 example modules and 1 root aggregator POM.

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
| `tenon-web` | `org.tenonframework.web` | JAX-RS style MVC on Netty 4, Request/Response/Context, server |
| `tenon-web-cors` | `org.tenonframework.web.cors` | CORS preflight and response header injection (leading `RequestFilter`) |
| `tenon-web-i18n` | `org.tenonframework.web.i18n` | YAML message bundles and per-request Locale resolution |
| `tenon-web-validator` | `org.tenonframework.web.validator` | JSR-303 controller argument validation with i18n messages |
| `tenon-web-static` | `org.tenonframework.web.staticres` | Classpath / filesystem static resource mapping |
| `tenon-web-security-shiro` | `org.tenonframework.web.shiro` | Apache Shiro 3 authentication / authorization with YAML filter chains |
| `tenon-web-websocket` | `org.tenonframework.web.websocket` | WebSocket endpoints, sessions, broadcasting and pipeline customization |
| `tenon-test` | `org.tenonframework.test` | JUnit 5 / TestNG integration, `@Stub`, HTTP test server |
| `tenon-app` | `org.tenonframework.app` | Bootstrap facade: read `config.yml` and start the server |

### Example modules

| Module | Responsibility |
| --- | --- |
| `example-mvc` | MVC example: controllers, services, interceptors, upload, download, custom AOP annotation |
| `example-data-mybatis` | MyBatis example: db1/db2 H2 + db3 MySQL, XML and annotation SQL mixed |
| `example-websocket` | WebSocket example: chat broadcast, `@Bean` echo endpoint, browser client and MVC coexistence |
| `example-test-case` | Centralized regression tests sharing one `config.yml` |

## Dependency direction

```text
tenon-core
  ├── tenon-log-logback
  └── tenon-ioc
        └── tenon-context
              ├── tenon-aop ──────────┐
              └── tenon-web ◄─────────┼── tenon-web-cors
                    │                 ├── tenon-web-i18n
                    │                 ├── tenon-web-static
                    │                 ├── tenon-web-validator (depends on i18n)
                    │                 ├── tenon-web-security-shiro
                    │                 └── tenon-web-websocket
                    │
              tenon-app (depends on web + other framework modules)
                    │
              tenon-test (depends on context / web / app)
                    │
              examples/*
```

`tenon-data-mybatis` depends on `tenon-aop` (transaction management) and `tenon-core`. All optional integration modules (AOP, MyBatis, CORS, i18n, Validator, Static, Shiro, WebSocket) self-register through the `TenonModuleProvider` SPI — see [Extension overview](/guide/extensions/).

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
5. Configure Logback, construct `TenonServer`, register the JVM shutdown hook;
6. Return the read-only `AppContext` to the caller.

### Container layer (`tenon-ioc` / `tenon-context`)

`ClassPathScanner` handles both directories and resources inside jars; `TenonModule` binds scanned classes, factory methods and condition results into Guice; `TenonTypeListener` handles `@Init` / `@Destroy` lifecycle callbacks. The public read-only interface is `AppContext extends BeanFactory, MessageSource`.

### Web layer (`tenon-web`)

`TenonServer` builds the Netty pipeline: `HttpServerCodec` → `HttpObjectAggregator` → `ChunkedWriteHandler` → `HttpHandler`. `HttpHandler` runs the filter chain on the event loop, then dispatches business work to the business pool (or virtual threads), limits concurrency with a `Semaphore`, and wraps the whole business handling in `ThreadValue.scope()`.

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
