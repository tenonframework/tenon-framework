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

When both provider jars coexist on the same classpath (for example in tests or while migrating), `undertow` is used by default. To select a different provider programmatically in embedded or test code, pass `ServerOptions.builder().serverName("tomcat")` to `ServerFactory.create(...)` (or `TenonHttpServer.startWithProvider(...)` in tests). There is no `app.server` configuration key.

## Provider configuration

Container-specific tuning lives under the top-level `server` node. Only the section for the active provider is applied; both kebab-case and camelCase keys are accepted.

```yaml
server:
  undertow:
    io-threads: 11         # XNIO IO threads; default max(2, CPU cores)
    worker-threads: 200    # XNIO workers; default max(4, CPU cores * 2)
    buffer-size: 16KB      # buffer size in bytes or size expression; default 16KB
  tomcat:
    max-threads: 200       # default max(4, CPU cores * 2)
    min-spare-threads: 4   # default min(4, max(2, maxThreads))
    connection-timeout: 20000
    keep-alive-timeout: 30000
    processor-cache: 500
```

| `server.undertow` | Default | Description |
| --- | --- | --- |
| `io-threads` | `max(2, CPU cores)` | XNIO IO thread count |
| `worker-threads` | `max(4, CPU cores * 2)` | XNIO worker thread count (request execution) |
| `buffer-size` | `16KB` | Buffer size; accepts bytes or `B`/`KB`/`MB` suffixes |

| `server.tomcat` | Default | Description |
| --- | --- | --- |
| `max-threads` | `max(4, CPU cores * 2)` | Connector maximum worker threads |
| `min-spare-threads` | `min(4, max(2, maxThreads))` | Connector minimum spare threads |
| `connection-timeout` | `20000` | Connection timeout in milliseconds |
| `keep-alive-timeout` | `30000` | Keep-alive timeout in milliseconds |
| `processor-cache` | `500` | Cached request processor count |

Any omitted key falls back to the container default above. Declared scalar leaves can be overridden externally using their dotted path (e.g. `-Dserver.undertow.io-threads=8`, `SERVER_TOMCAT_MAX_THREADS=100`).

## Shared behavior

All providers run the same `RequestDispatcher`, so the MVC contract is identical:

* JAX-RS style routes, path/query/header/cookie binding, `Context` / `Request` / `Response` identity and `ThreadValue` scope;
* `RequestFilter` short-circuits, `InterceptorChain`, `ArgumentResolver`, validation and serialization;
* multipart uploads, `RawBody` downloads and `StreamBody` streaming responses;
* requests execute directly on container worker threads; concurrency, connection limits and accept backlog are managed by the container;
* graceful shutdown: stop admitting requests, wait for in-flight exchanges, then release container resources and close `AppContext`.

For embedded or test usage, `ServerFactory.create(ServerOptions).start()` returns a `Server` handle exposing `name()`, `boundPort()`, `startAsync()` and `stop()`. `examples/example-test-case` contains `ServerProviderSwitchTest`, which verifies the same MVC contract against both providers.
