# Pluggable server SPI

Tenon separates its container-neutral MVC core from the HTTP transport. `tenon-web` holds routing, DI binding, serialization, validation and the request/response abstractions; `tenon-server` defines the `Server` / `ServerProvider` SPI plus the shared `AbstractServer` lifecycle and `RequestDispatcher` pipeline. A provider module adapts one concrete HTTP container to `HttpExchange` and registers itself through `ServiceLoader<ServerProvider>`.

## Providers

| Module | Provider name | Container | Notes |
| --- | --- | --- | --- |
| `tenon-server-undertow` | `undertow` | Undertow 2.3 (XNIO) | Default in the examples; blocking handler + XNIO worker threads |
| `tenon-server-tomcat` | `tomcat` | Embedded Tomcat 11 (Jakarta Servlet) | Synchronous servlet bridging to the shared dispatcher |

## Switching servers

Depend on **one** provider module and no explicit configuration is needed — `ServerFactory` discovers the single `ServerProvider` on the classpath automatically:

```xml
<!-- Undertow (default) -->
<dependency>
  <groupId>org.tenonframework</groupId>
  <artifactId>tenon-server-undertow</artifactId>
</dependency>
```

Replace that artifact with `tenon-server-tomcat` to switch containers. No controller, filter, interceptor or configuration change is required.

When both provider jars coexist on the same classpath (for example in tests or while migrating), select one explicitly with `app.server`:

```yaml
app:
  server: undertow   # undertow | tomcat
```

`app.server` can also be supplied externally (`--app.server=tomcat`, `-Dapp.server=tomcat`, `APP_SERVER=tomcat`) and takes precedence over automatic single-provider discovery. If multiple providers are present and `app.server` is unset, startup fails with a diagnostic listing the discovered providers.

## Shared behavior

All providers run the same `RequestDispatcher`, so the MVC contract is identical:

* JAX-RS style routes, path/query/header/cookie binding, `Context` / `Request` / `Response` identity and `ThreadValue` scope;
* `RequestFilter` short-circuits, `InterceptorChain`, `ArgumentResolver`, validation and serialization;
* multipart uploads, `RawBody` downloads and `StreamBody` streaming responses;
* requests execute directly on container worker threads; concurrency, connection limits and accept backlog are managed by the container;
* graceful shutdown: stop admitting requests, wait for in-flight exchanges, then release container resources and close `AppContext`.

For embedded or test usage, `ServerFactory.create(ServerOptions).start()` returns a `Server` handle exposing `name()`, `boundPort()`, `startAsync()` and `stop()`. `examples/example-test-case` contains `ServerProviderSwitchTest`, which verifies the same MVC contract against both providers.
