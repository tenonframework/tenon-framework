# Extension overview

All optional Tenon capabilities are independent modules **auto-wired through the `TenonModuleProvider` SPI** with no Java config class required. Adding the dependency wires the module; the OpenAPI document endpoint and the embedded Swagger UI additionally require their `enabled` flags to be set explicitly in `config.yml`.

## How it works

Each extension module declares its Provider in `src/main/resources/META-INF/services/org.tenonframework.ioc.bind.TenonModuleProvider`:

```java
public interface TenonModuleProvider {
    Module getModule();
    default int order() { return 0; }
}
```

`App.start()` discovers all Providers with `ServiceLoader` and installs their Guice `Module`s in ascending `order()`. `tenon-maven-plugin` nests dependency jars intact, so each jar's `META-INF/services` descriptors are visible inside the executable archive.

## Built-in provider order

| order | Module | Registers |
| --- | --- | --- |
| 50 | `tenon-web-cors` | `CorsConfiguration` + `CorsFilter` |
| 50 | `tenon-aop` | `AopModule` (method interception) |
| 51 | `tenon-web-i18n` | `I18nConfiguration`, `LocaleResolver`, `MessageSource`, `I18nFilter` |
| 52 | `tenon-web-validator` | `ValidatorConfiguration`, `Jsr303ArgumentValidator` |
| 53 | `tenon-web-static` | `StaticConfiguration`, `StaticResourceFilter` |
| 54 | `tenon-web-security-shiro` | `ShiroConfiguration`, `SecurityManager`, `ShiroInterceptor` |
| 60 | `tenon-doc-swagger` | `SwaggerDocsFilter` (OpenAPI 3.1 generation) |
| 61 | `tenon-doc-swagger-ui` | `SwaggerUiFilter` (embedded Swagger UI) |
| 100 | `tenon-data-mybatis` | Datasources, mapper beans, transaction manager |

## Unified configuration precedence

Every extension module follows the same convention:

```text
@Bean-declared config object  >  YAML subsection in config.yml  >  code defaults
```

| Module | YAML node | `@Bean` type |
| --- | --- | --- |
| CORS | `web.cors` | `CorsConfiguration` |
| i18n | `web.i18n` | `I18nConfiguration` |
| Validator | `web.validator` | `ValidatorConfiguration` |
| Static | `web.static` | `StaticConfiguration` |
| Shiro | `web.security.shiro` / `web.shiro` | `ShiroConfiguration` |
| OpenAPI 3.1 | `doc.swagger` | `SwaggerConfiguration` |
| Swagger UI | `doc.swagger-ui` | `SwaggerUiConfiguration` |

```java
@Config
public class WebBeans {
    @Bean
    public CorsConfiguration cors() {
        return new CorsConfiguration()
                .setAllowedOrigins("https://app.example.com")
                .setPathPatterns("/api/**");
    }
}
```

::: tip Default impact
With no `filter-chains` configured, the Shiro interceptor is a no-op, so merely adding the dependency does not change existing routes. Other modules all have an `enabled` switch that can be turned off in `config.yml`.
:::

## Two extension points

| Type | Execution point | Module examples |
| --- | --- | --- |
| `RequestFilter` (container worker thread, before routing) | CORS, i18n, static resources, OpenAPI docs, Swagger UI | Can handle requests with no route (e.g. OPTIONS preflight) |
| `Interceptor` (container worker thread, after routing) | Shiro | Can access `Route` and use the thread-bound `Subject` |

Custom extensions can also implement `RequestFilter` / `Interceptor` directly and mark them `@Component`; see [Filters, interceptors and path matching](/guide/web/filter-interceptor).

## Chapter navigation

- [CORS](/guide/extensions/cors)
- [i18n](/guide/extensions/i18n)
- [Validator](/guide/extensions/validator)
- [Static resources](/guide/extensions/static)
- [Shiro security](/guide/extensions/shiro)
- [OpenAPI 3.1 documentation (Swagger)](/guide/extensions/swagger)
- [Embedded Swagger UI](/guide/extensions/swagger-ui)
- [MyBatis multi-datasource](/guide/data/mybatis) (also SPI-wired)
