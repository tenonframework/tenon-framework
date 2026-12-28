# Graceful shutdown

## Container worker threads

`RequestDispatcher` runs directly on the container's worker threads — there is no separate business pool, queue, limiter or admission counter. Concurrency is governed by the container:

```yaml
app:
  worker-threads: 8   # Undertow XNIO worker threads / Tomcat maxThreads
```

- `worker-threads` defaults to `max(2, CPU cores × 2)`.
- Undertow uses `BlockingHandler` on XNIO worker threads; Tomcat runs the servlet synchronously on its worker threads.
- Every request is wrapped in `ThreadValue.runInScope(...)` with a `RequestScopeContext`; see [Scoped values](/guide/thread-value).
- Connection limits, accept backlog and socket timeouts are managed by the container itself. Undertow's `SHUTDOWN_TIMEOUT` and Tomcat's connector timeouts bound how long shutdown waits for in-flight exchanges.

::: tip Sizing on small hosts
Size `worker-threads` against the CPU count, heap and downstream connection pools. Because controller code occupies a container thread for the entire request, slow downstream calls reduce available concurrency directly. On a 4-core / 8 GB host, the default of 8 (or 16 for mixed I/O workloads) is a reasonable starting point.
:::

## Shutdown order

`Server.stop()` (on `AbstractServer`) is **idempotent**, so the shutdown hook and tests may call it concurrently:

```text
1. Stop admitting requests
   └─ Undertow GracefulShutdownHandler.shutdown() / Tomcat connector stop
2. Wait for in-flight exchanges to write their responses
   └─ Undertow awaitShutdown(5000ms) / Tomcat connector drain
3. Release container resources
   └─ Undertow.stop() / Tomcat stop+destroy (doStop)
4. Close application context → fire @PreDestroy
```

The container stays alive until active requests finish, so handlers can still write their responses. `@PreDestroy` callbacks fire only after that drain completes.

## Programmatic lifecycle

`Server` is exposed for tests and embedded scenarios that manage the lifecycle themselves:

```java
Server server = ServerFactory.create(ServerOptions.builder()
        .port(port)
        .appContext(configurableAppContext)
        .webConfig(webConfig)
        .build());
server.startAsync();
int actualPort = server.boundPort();
// ...
server.stop();
```

`ServerFactory` uses the single provider dependency on the classpath, or defaults to Undertow when multiple providers are present — see [Pluggable server SPI](/guide/web/server).

## Verifying lifecycle callbacks

```java
@PreDestroy
public void destroy() { LOG.info("released"); }
```

A normal shutdown (including the JVM shutdown hook) fires `@PreDestroy`; container close is idempotent and the destruction registry is isolated per application context. See [Application context](/guide/app-context).

## Common pitfalls

| Symptom | Cause |
| --- | --- |
| Responses cannot be written during shutdown | Container IO was closed early; call `Server.stop()` instead of stopping the container directly |
| `@PreDestroy` did not run | `kill -9` / `System.exit` bypassed the hook and `stop()` was not called |
| Shutdown hangs | A long-running request exceeds the container's shutdown drain window |

## Next steps

- [Application context](/guide/app-context)
- [Testing](/guide/testing)
- [Configuration keys](/reference/config)
