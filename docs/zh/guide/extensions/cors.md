# CORS 跨域

`tenon-web-cors` 实现为一个**前置 `RequestFilter`**，运行在容器 IO / worker 线程、**路由匹配之前**。因此即便没有控制器路由，预检 `OPTIONS` 也能得到 `204`。

## 启用

只需把模块加入 classpath，它会通过 `TenonModuleProvider` SPI 自注册（order 50）。

## YAML 配置

```yaml
web:
  cors:
    enabled: true
    allowed-origins: ["https://example.com"]
    allowed-methods: [GET, POST, PUT, DELETE, OPTIONS]
    allowed-headers: [Content-Type, Authorization]
    exposed-headers: [X-Request-Id]
    allow-credentials: false
    max-age: 1800
    path-patterns: ["/api/**"]
```

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `allowed-origins` | 空 | 允许的来源；`*` 表示任意 |
| `allowed-methods` | `GET, POST, PUT, DELETE, OPTIONS` | 允许的方法 |
| `allowed-headers` | 空 | 允许的请求头 |
| `exposed-headers` | 空 | 暴露给浏览器的响应头 |
| `allow-credentials` | `false` | 是否允许携带凭证 |
| `max-age` | `1800` | 预检缓存秒数 |
| `path-patterns` | `/**` | 生效路径，Ant 风格 |

`path-patterns` 支持 `/**`、`/api/**`、`/api/*` 与精确路径，底层复用 `PathMatcher.antMatch`。

## @Bean 配置（优先）

```java
@Config
public class WebBeans {
    @Bean
    public CorsConfiguration cors() {
        return new CorsConfiguration()
                .setEnabled(true)
                .setAllowedOrigins("https://app.example.com", "https://admin.example.com")
                .setAllowedMethods("GET", "POST", "OPTIONS")
                .setAllowedHeaders("Content-Type", "Authorization")
                .setExposedHeaders("X-Request-Id")
                .setAllowCredentials(true)
                .setMaxAge(3600)
                .setPathPatterns("/api/**");
    }
}
```

`CorsConfiguration` 的 setter 都返回 `this`，支持链式调用；集合类 setter 同时接受 varargs 与 `Iterable`。`@Bean` 优先于 YAML。

## 行为细节

| 情况 | 行为 |
| --- | --- |
| 预检 `OPTIONS` + 允许来源 | 直接返回 `204` 与 CORS 头，短路后续路由 |
| 实际请求 + 允许来源 | 注入 `Access-Control-Allow-Origin` 等头，继续路由 |
| `allow-credentials: true` | 响应回显**具体来源**而不是 `*`（浏览器拒绝带凭证的 `*`） |
| 无 `Origin` 头 | 原样放行，不注入头 |
| 来源不在白名单 | 原样放行（不注入头），由浏览器拦截 |

## 常见坑

- 预检 404：通常是扩展模块没进 classpath，或 fat jar 未合并 `META-INF/services`。
- 带凭证仍失败：`allowed-origins` 写了 `*`，或 `path-patterns` 没覆盖预检路径。
- 自定义头不被允许：把该头加入 `allowed-headers`，并在 `exposed-headers` 里声明需要前端读取的响应头。

## 下一步

- [扩展机制总览](/zh/guide/extensions/)
- [过滤器、拦截器与路径匹配](/zh/guide/web/filter-interceptor)
- [配置项速查](/zh/reference/config)
