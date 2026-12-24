# Introduction

Tenon is a lightweight Java application framework built on **Guice 7** and **Netty 4**. It provides JAX-RS style routing, a small IOC container, Guice method-interceptor AOP, multi-datasource MyBatis integration and an embedded HTTP server.

## Design choices

| Choice | Implementation |
| --- | --- |
| Single configuration source | Everything starts from `config.yml` on the classpath; no XML or stacks of Java config classes |
| Explicit precedence | Test properties > main args > JVM system properties > environment variables > file values |
| Opt-in wiring | Optional modules are discovered via the `TenonModuleProvider` SPI; adding a dependency enables them, omitting it has zero impact |
| Clear responsibility layers | Netty event loops only handle the protocol and pre-filters; controller calls run on an isolated business pool |
| Predictable lifecycle | A read-only `AppContext` is exposed to business code; only the bootstrap layer holds `ConfigurableAppContext` |
| No state leakage | Request-level state goes through `ThreadValue`, using structured scopes on Java 25 |

## Runtime requirements

| Item | Requirement |
| --- | --- |
| Compile baseline | Java 17 (`--release 17`), Maven 3.8+ |
| Recommended runtime | Java 25 |
| Compatible runtimes | Java 17 / 21 (virtual threads must be off) |
| Virtual threads | Java 21+, enabled with `app.virtual-threads: true` |
| Core dependencies | Guice 7.0.0, Netty 4.2.22.Final, Jackson 2.17.2, Jakarta RESTful Web Services 4.0 |

## Life of a request

```text
Netty event loop
  └─ HttpServerCodec / HttpObjectAggregator / ChunkedWriteHandler
       └─ RequestFilter chain (ascending order, may short-circuit; CORS / i18n / static here)
            └─ RouteTrie route matching
                 └─ Dispatch to business pool (Semaphore-limited)
                      └─ ThreadValue.scope() opens a structured scope
                           ├─ Argument resolution (path / query / form / JSON / upload / Context)
                           ├─ ArgumentValidator chain (JSR-303)
                           ├─ Interceptor.beforeHandle (ascending, may short-circuit)
                           ├─ Controller method (Guice AOP applies here)
                           ├─ Interceptor.afterHandle (descending)
                           └─ Interceptor.finalProcess (finally, descending)
                 └─ ResponseWriter writes out (JSON / RawBody / StreamBody)
```

The key difference: `RequestFilter` runs on the **event loop**, **before** route matching, and sees every request; `Interceptor` runs on the **business thread**, **after** route matching, and can access the `Route`. Shiro's `Subject` is bound here too.

## Next steps

- [Quick start](/guide/getting-started): build the first runnable application
- [Architecture](/guide/architecture): responsibilities and dependency direction of the 23 Maven modules
- [Configuration](/guide/configuration): get `config.yml` right
- [Remote calls](/guide/rpc): `@Remote` proxies, deadlines, retries and gRPC services
