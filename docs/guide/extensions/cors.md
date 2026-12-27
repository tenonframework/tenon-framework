# CORS

`tenon-web-cors` is implemented as a **leading `RequestFilter`** running on the container IO / worker thread, **before route matching**. Even without a controller route, a preflight `OPTIONS` therefore gets a `204`.

## Enable

Just put the module on the classpath; it self-registers through the `TenonModuleProvider` SPI (order 50).

## YAML configuration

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

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `allowed-origins` | empty | Allowed origins; `*` means any |
| `allowed-methods` | `GET, POST, PUT, DELETE, OPTIONS` | Allowed methods |
| `allowed-headers` | empty | Allowed request headers |
| `exposed-headers` | empty | Response headers exposed to the browser |
| `allow-credentials` | `false` | Allow credentials |
| `max-age` | `1800` | Preflight cache seconds |
| `path-patterns` | `/**` | Applicable paths, Ant style |

`path-patterns` supports `/**`, `/api/**`, `/api/*` and exact paths, reusing `PathMatcher.antMatch` underneath.

## @Bean configuration (takes priority)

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

`CorsConfiguration` setters return `this` for chaining; collection setters accept both varargs and `Iterable`. `@Bean` wins over YAML.

## Behavior details

| Case | Behavior |
| --- | --- |
| Preflight `OPTIONS` + allowed origin | Return `204` with CORS headers directly, short-circuiting later routing |
| Actual request + allowed origin | Inject `Access-Control-Allow-Origin` etc., continue routing |
| `allow-credentials: true` | Echo the **specific origin** instead of `*` (browsers reject `*` with credentials) |
| No `Origin` header | Pass through unchanged, no headers injected |
| Origin not in whitelist | Pass through unchanged (no headers), the browser blocks it |

## Common pitfalls

- Preflight returns 404: usually the extension is not on the classpath, or the fat jar did not merge `META-INF/services`.
- Credentialed requests still fail: `allowed-origins` is `*`, or `path-patterns` does not cover the preflight path.
- Custom headers not allowed: add them to `allowed-headers`, and declare response headers the frontend needs to read in `exposed-headers`.

## Next steps

- [Extension overview](/guide/extensions/)
- [Filters, interceptors and path matching](/guide/web/filter-interceptor)
- [Configuration keys](/reference/config)
