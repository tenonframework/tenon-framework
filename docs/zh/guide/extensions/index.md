# 扩展机制总览

Tenon 的可选能力都是**加依赖即生效**的独立模块，通过 `TenonModuleProvider` SPI 自动装配，不需要写 Java 配置类。

## 工作原理

每个扩展模块在 `src/main/resources/META-INF/services/org.tenonframework.ioc.bind.TenonModuleProvider` 中声明自己的 Provider：

```java
public interface TenonModuleProvider {
    Module getModule();
    default int order() { return 0; }
}
```

`App.start()` 用 `ServiceLoader` 发现全部 Provider，按 `order()` 升序把 Guice `Module` 装进容器。`tenon-maven-plugin` 原样嵌套依赖 jar，各 jar 的 `META-INF/services` 在可执行归档中同样可见。

## 内置 Provider 顺序

| order | 模块 | 注册内容 |
| --- | --- | --- |
| 50 | `tenon-web-cors` | `CorsConfiguration` + `CorsFilter` |
| 50 | `tenon-aop` | `AopModule`（方法拦截） |
| 51 | `tenon-web-i18n` | `I18nConfiguration`、`LocaleResolver`、`MessageSource`、`I18nFilter` |
| 52 | `tenon-web-validator` | `ValidatorConfiguration`、`Jsr303ArgumentValidator` |
| 53 | `tenon-web-static` | `StaticConfiguration`、`StaticResourceFilter` |
| 54 | `tenon-web-security-shiro` | `ShiroConfiguration`、`SecurityManager`、`ShiroInterceptor` |
| 60 | `tenon-doc-swagger` | `SwaggerDocsFilter`（OpenAPI 3.1 文档生成） |
| 61 | `tenon-doc-swagger-ui` | `SwaggerUiFilter`（内嵌 Swagger UI） |
| 100 | `tenon-data-mybatis` | 数据源、Mapper Bean、事务管理器 |

## 统一的配置优先级

所有扩展模块遵循同一约定：

```text
@Bean 声明的配置对象  >  config.yml 中的 YAML 子节  >  代码默认值
```

| 模块 | YAML 节点 | `@Bean` 类型 |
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

::: tip 默认关闭影响
Shiro 模块在未配置 `filter-chains` 时拦截器是 no-op，仅加依赖不会改变现有路由。OpenAPI 文档端点与内嵌 Swagger UI 默认关闭，需在 `config.yml` 中显式 `enabled: true`；其他模块都有 `enabled` 开关，可在 `config.yml` 里关掉。
:::

## 两种扩展点

| 类型 | 执行位置 | 模块示例 |
| --- | --- | --- |
| `RequestFilter`（容器工作线程，路由前） | CORS、i18n、静态资源、OpenAPI 文档、Swagger UI | 能处理无路由的请求（如 OPTIONS 预检） |
| `Interceptor`（容器工作线程，路由后） | Shiro | 能拿到 `Route`、使用线程绑定的 `Subject` |

自定义扩展也可以直接实现 `RequestFilter` / `Interceptor` 并标 `@Component`，详见 [过滤器、拦截器与路径匹配](/zh/guide/web/filter-interceptor)。

## 章节导航

- [CORS 跨域](/zh/guide/extensions/cors)
- [国际化 i18n](/zh/guide/extensions/i18n)
- [参数校验 Validator](/zh/guide/extensions/validator)
- [静态资源](/zh/guide/extensions/static)
- [Shiro 安全](/zh/guide/extensions/shiro)
- [OpenAPI 3.1 文档（Swagger）](/zh/guide/extensions/swagger)
- [内嵌 Swagger UI](/zh/guide/extensions/swagger-ui)
- [MyBatis 多数据源](/zh/guide/data/mybatis)（同属 SPI 装配）
