# Filters, interceptors and path matching

Tenon offers two cross-cutting mechanisms acting at different points in the request lifecycle.

| Dimension | `RequestFilter` | `Interceptor` |
| --- | --- | --- |
| Execution thread | Container worker thread | Container worker thread |
| Timing | **Before route matching** | **After** route matching, argument resolution and validation |
| Sees | Every request (including OPTIONS with no route) | Only requests matching a route; can access `Route` |
| Short-circuit | `filter()` returns `false` | `beforeHandle()` returns `false` |
| Typical use | CORS preflight, static resources, i18n Locale resolution | Auth, timing, Shiro Subject binding |
| Discovery | Beans in the IOC container, ascending `order()` | Same |

## RequestFilter

```java
public interface RequestFilter {
    default PathMatcher pathMatcher() { return null; }
    default boolean matches(Request request) { /* delegates to pathMatcher */ }
    boolean filter(Context context);      // true to continue, false to short-circuit
    default int order() { return 0; }
}
```

```java
@Component
public class TraceFilter implements RequestFilter {

    private final PathMatcher pathMatcher = PathMatcher.build()
            .include("/api/**")
            .exclude(List.of("/api/health"));

    @Override public PathMatcher pathMatcher() { return pathMatcher; }

    @Override
    public boolean filter(Context context) {
        context.response().header("X-Trace-Id", UUID.randomUUID().toString());
        return true;   // continue to route matching
    }

    @Override public int order() { return 5; }
}
```

Short-circuit example (write the response before returning `false`):

```java
@Override
public boolean filter(Context context) {
    context.response().status(429);
    context.response().body(Map.of("error", "rate limited"));
    return false;
}
```

## Interceptor

```java
public interface Interceptor {
    default PathMatcher pathMatcher() { return null; }
    default boolean matches(Context context, Route route) { /* delegates to pathMatcher */ }

    default boolean beforeHandle(Context context, Route route) { return true; }
    default void afterHandle(Context context, Route route, Object result) { }
    default void finalProcess(Context context, Route route, Throwable error) { }
    default int order() { return 0; }
}
```

Execution order (`InterceptorChain`):

```text
beforeHandle  ascending order
  → Controller method
afterHandle   descending order
finalProcess  descending order, always in finally (including short-circuits and exceptions)
```

`finalProcess`'s `error` argument is `null` on a clean run. It runs even when `beforeHandle` short-circuits or the controller throws — ideal for resource cleanup (Shiro removes `ThreadContext` here).

Full example:

```java
@Component
public class TimingInterceptor implements Interceptor {

    private static final String START = "timing.start";

    @Override
    public boolean beforeHandle(Context context, Route route) {
        context.request().setAttribute(START, System.nanoTime());
        return true;
    }

    @Override
    public void afterHandle(Context context, Route route, Object result) {
        Object start = context.request().attribute(START);
        if (start instanceof Long) {
            long costMs = (System.nanoTime() - (Long) start) / 1_000_000L;
            context.response().header("X-Timing-Cost-Ms", String.valueOf(costMs));
        }
    }

    @Override
    public void finalProcess(Context context, Route route, Throwable error) {
        LOG.info(route.getHttpMethod() + " " + route.getPath()
                + (error == null ? " ok" : " failed: " + error));
    }

    @Override public int order() { return 10; }
}
```

You can also fully customize the matching condition by overriding `matches`:

```java
@Override
public boolean matches(Context context, Route route) {
    return route.getPath().startsWith("/users/secure");
}
```

## PathMatcher

`PathMatcher` is the unified rule for declaring applicable URLs on `RequestFilter` / `Interceptor`, in `org.tenonframework.web.route`.

```java
private final PathMatcher pathMatcher = PathMatcher.build()
        .include("/api/**", "/admin/**")     // varargs or Collection
        .exclude("/api/health", "/admin/login");

@Override public PathMatcher pathMatcher() { return pathMatcher; }
```

| API | Description |
| --- | --- |
| `build()` | Create an empty matcher (no terminating `build()` step) |
| `include(String...)` / `include(Collection)` | Append include rules |
| `exclude(String...)` / `exclude(Collection)` | Append exclude rules |
| `match(String path)` | Whether a path matches; thread-safe read-only |
| `getIncludes()` / `getExcludes()` | Unmodifiable rule views |
| `static antMatch(pattern, path)` | Match one Ant rule; reused by CORS / static modules |

Rules:

- Ant syntax: `**` matches zero or more path segments, `*` and `?` match within a single segment, literals match the whole path.
- **exclude takes precedence over include**; with no include rules, all paths match (still subject to excludes).
- `/**` or `*` matches every path.
- A pattern without a leading `/` gets one added; `match()` strips the query string and normalizes the path.

::: warning Store the matcher as a field
`pathMatcher()` is called on every request. Build it once and return it from a `final` field as above, otherwise the rule set is rebuilt per request. The JavaDoc also requires that configuration be completed before publication.
:::

## Built-in filters / interceptors

| Component | Type | Purpose |
| --- | --- | --- |
| `CorsFilter` | `RequestFilter` | Preflight OPTIONS and response header injection |
| `I18nFilter` | `RequestFilter` | Resolve Locale per request and write `Content-Language` |
| `StaticResourceFilter` | `RequestFilter` | Short-circuit when a static file matches |
| `ShiroInterceptor` | `Interceptor` | Bind `Subject`, run filter chain, write session cookie |

`CorsFilter` and `StaticResourceFilter` use `PathMatcher.antMatch` for single rules instead of going through `pathMatcher()`.

## Next steps

- [CORS](/guide/extensions/cors)
- [Static resources](/guide/extensions/static)
- [Shiro security](/guide/extensions/shiro)
