# 过滤器、拦截器与路径匹配

Tenon 提供两种横切机制，作用在请求生命周期的不同位置。

| 维度 | `RequestFilter` | `Interceptor` |
| --- | --- | --- |
| 执行线程 | Netty 事件循环 | 业务线程池 |
| 执行时机 | **路由匹配之前** | 路由匹配、参数解析与校验**之后** |
| 能看到 | 所有请求（含无路由的 OPTIONS） | 仅匹配到路由的请求，可拿到 `Route` |
| 短路方式 | `filter()` 返回 `false` | `beforeHandle()` 返回 `false` |
| 典型用途 | CORS 预检、静态资源、i18n Locale 解析 | 鉴权、计时、Shiro Subject 绑定 |
| 发现方式 | IOC 容器中的 Bean，按 `order()` 升序 | 同左 |

## RequestFilter

```java
public interface RequestFilter {
    default PathMatcher pathMatcher() { return null; }
    default boolean matches(Request request) { /* 委托 pathMatcher */ }
    boolean filter(Context context);      // true 继续，false 短路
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
        return true;   // 继续路由匹配
    }

    @Override public int order() { return 5; }
}
```

短路示例（返回 `false` 前必须先写好响应）：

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
    default boolean matches(Context context, Route route) { /* 委托 pathMatcher */ }

    default boolean beforeHandle(Context context, Route route) { return true; }
    default void afterHandle(Context context, Route route, Object result) { }
    default void finalProcess(Context context, Route route, Throwable error) { }
    default int order() { return 0; }
}
```

执行顺序（`InterceptorChain`）：

```text
beforeHandle  按 order 升序
  → Controller 方法
afterHandle   按 order 降序
finalProcess  按 order 降序，且总在 finally 中执行（含短路与异常）
```

`finalProcess` 的 `error` 参数在干净执行时为 `null`。即便 `beforeHandle` 短路或控制器抛异常，`finalProcess` 也会执行——适合清理资源（Shiro 就在这里移除 `ThreadContext`）。

完整示例：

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

也可以完全自定义匹配条件（覆盖 `matches`）：

```java
@Override
public boolean matches(Context context, Route route) {
    return route.getPath().startsWith("/users/secure");
}
```

## PathMatcher

`PathMatcher` 是 `RequestFilter` / `Interceptor` 声明适用 URL 的统一规则，位于 `org.tenonframework.web.route`。

```java
private final PathMatcher pathMatcher = PathMatcher.build()
        .include("/api/**", "/admin/**")     // varargs 或 Collection
        .exclude("/api/health", "/admin/login");

@Override public PathMatcher pathMatcher() { return pathMatcher; }
```

| API | 说明 |
| --- | --- |
| `build()` | 创建空 matcher（没有终止 `build()` 步骤） |
| `include(String...)` / `include(Collection)` | 追加包含规则 |
| `exclude(String...)` / `exclude(Collection)` | 追加排除规则 |
| `match(String path)` | 判断路径是否命中，线程安全只读 |
| `getIncludes()` / `getExcludes()` | 不可修改的规则视图 |
| `static antMatch(pattern, path)` | 单条 Ant 规则匹配，CORS / 静态资源模块复用 |

规则：

- Ant 语法：`**` 匹配零个或多个路径段，`*` 与 `?` 在单个段内匹配，字面量匹配整条路径。
- **exclude 优先于 include**；没有 include 规则时匹配所有路径（仍受 exclude 限制）。
- `/**` 或 `*` 匹配全部路径。
- 无前导 `/` 的模式会自动补 `/`；`match()` 会去掉查询串并规范化路径。

::: warning 把 matcher 存成成员
`pathMatcher()` 每次请求都会被调用。务必像上面那样构建一次、放进 `final` 字段再返回，避免每请求重建规则集合。JavaDoc 也明确要求"配置必须在发布前完成"。
:::

## 内置过滤器 / 拦截器

| 组件 | 类型 | 作用 |
| --- | --- | --- |
| `CorsFilter` | `RequestFilter` | 预检 OPTIONS 与响应头注入 |
| `I18nFilter` | `RequestFilter` | 按请求解析 Locale 并写入 `Content-Language` |
| `StaticResourceFilter` | `RequestFilter` | 静态文件命中即短路 |
| `ShiroInterceptor` | `Interceptor` | 绑定 `Subject`、执行过滤链、写 session cookie |

`CorsFilter` 与 `StaticResourceFilter` 直接用 `PathMatcher.antMatch` 做单规则匹配，不通过 `pathMatcher()`。

## 下一步

- [CORS 跨域](/zh/guide/extensions/cors)
- [静态资源](/zh/guide/extensions/static)
- [Shiro 安全](/zh/guide/extensions/shiro)
