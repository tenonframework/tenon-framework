# Graceful shutdown and concurrency control

## Business pool

`TenonServer` keeps protocol handling on the Netty event loop and dispatches controller calls to an isolated business pool:

```yaml
app:
  biz-threads: 8                 # business concurrency / fixed pool size
  virtual-threads: false         # Java 21+ may set true to use virtual threads
  biz-queue-capacity: 100        # bounded business queue capacity
  biz-queue-timeout-millis: 2000 # max queue wait before 503; 0 disables
```

- `biz-threads` defaults to `max(2, CPU cores × 2)` (8 on a 4-core host).
- With `virtual-threads: false`, a `ThreadPoolExecutor` runs `bizThreads` platform threads backed by a **bounded** `ArrayBlockingQueue` and `AbortPolicy`. The queue capacity defaults to `max(100, bizThreads × 10)`.
- With `virtual-threads: true`, `new Semaphore(bizThreads, true)` caps concurrency via non-blocking `tryAcquire()` on the event loop, so the event loop never parks waiting for a permit.
- Overload fails fast with **HTTP 503** (`{"error":"server overloaded"}` plus `Retry-After: 1`) when the queue is full or permits are exhausted. A queued task that waits longer than `biz-queue-timeout-millis` is removed from the queue by an event-loop timer and answered with 503 (`{"error":"request queue timeout"}`), releasing the aggregated request body immediately; `0` disables the deadline.
- Disconnected clients are skipped before controller execution to avoid ghost work.
- During shutdown, `accepting=false` makes new requests return 503.
- Every business task is wrapped in `ThreadValue.scope().run(...)`, see [Scoped values](/guide/thread-value).

::: tip Sizing on small hosts
Size `biz-threads` against the CPU count, heap and downstream connection pools. On a 4-core / 8 GB host, the default of 8 (or 16 for mixed I/O workloads) is a safer starting point than a large fixed pool. Keep `biz-queue-capacity` small enough to bound memory held by queued request bodies, and set `biz-queue-timeout-millis` below the client timeout so slow requests shed load instead of piling up.
:::

## Shutdown order

`TenonServer.stop()` follows a fixed order and is **idempotent**, so the shutdown hook and tests may call it concurrently:

```text
1. accepting=false          atomically reject new requests (HTTP 503)
2. Close the listening channel
3. Wait for in-flight tasks  awaitTermination(drain-timeout-seconds)
   └─ on timeout shutdownNow(), then wait force-timeout-seconds
4. Stop Netty event loops    shutdownGracefully(quietPeriod, timeout)
5. Close application context → fire @PreDestroy
```

::: tip Why event loops stop last
Keeping the event loops until the business pool drains ensures in-flight handlers can still write responses back. Tasks are only forcibly interrupted after the drain grace period.
:::

## Configurable timeouts

Four values under `app.shutdown`, all in **seconds**:

```yaml
app:
  shutdown:
    drain-timeout-seconds: 30       # awaitTermination after shutdown()
    force-timeout-seconds: 5        # awaitTermination after shutdownNow()
    netty-quiet-period-seconds: 0   # shutdownGracefully quietPeriod
    netty-timeout-seconds: 10       # shutdownGracefully timeout
```

| Key | Default | Corresponding call |
| --- | --- | --- |
| `drain-timeout-seconds` | 30 | `ExecutorService.awaitTermination` before `shutdownNow()` |
| `force-timeout-seconds` | 5 | `awaitTermination` after `shutdownNow()` |
| `netty-quiet-period-seconds` | 0 | `shutdownGracefully(quietPeriod, ...)` |
| `netty-timeout-seconds` | 10 | `shutdownGracefully(..., timeout, ...)` |

Both kebab-case and camelCase (e.g. `drainTimeoutSeconds`) are accepted, and all can be overridden by same-name environment variables, system properties, CLI arguments or `@TenonTest(properties)`.

## Programmatic lifecycle

`TenonServer` is exposed for tests and embedded scenarios that manage the lifecycle themselves:

```java
TenonServer server = new TenonServer(port, configurableAppContext, webConfig, shutdownConfig, false);
server.startAsync();
int actualPort = server.boundPort();
// ...
server.stop();
```

Constructor overloads accept explicit `MultipartConfig`, `SerializationConfig`, `ShutdownConfig` and others; the legacy single-`drainTimeoutSeconds` constructor is `@Deprecated`, so pass a full `ShutdownConfig` instead.

## Verifying lifecycle callbacks

```java
@PreDestroy
public void destroy() { LOG.info("released"); }
```

A normal shutdown (including the JVM shutdown hook) fires `@PreDestroy`; container close is idempotent and the destruction registry is isolated per application context. See [Application context](/guide/app-context).

## Common pitfalls

| Symptom | Cause |
| --- | --- |
| Responses cannot be written during shutdown | Event loop was closed early; use the full `TenonServer.stop()` sequence |
| `@PreDestroy` did not run | `kill -9` / `System.exit` bypassed the hook and `stop()` was not called |
| Shutdown hangs | `drain-timeout-seconds` too large with long tasks; tune to your SLA and set `force-timeout-seconds` |
| Virtual thread startup fails | Runtime is below Java 21 |

## Next steps

- [Application context](/guide/app-context)
- [Testing](/guide/testing)
- [Configuration keys](/reference/config)
