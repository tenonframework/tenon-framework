# 注解速查

## IOC（`org.tenonframework.ioc.mark`）

| 注解 | 目标 | 关键属性 | 说明 |
| --- | --- | --- | --- |
| `@Component` | 类 | `value` | 单例 Bean |
| `@Config` | 类 | — | 配置类，扫描其 `@Bean` 方法 |
| `@Bean` | 方法 | `value`（别名） | 工厂方法创建单例 |
| `@Value` | 字段 / 参数 / 方法 | `value`（`${key}`） | 注入配置值 |
| `@RequestScope` | 类 / 方法 | — | 请求作用域 |
| `@ConditionalOnProperty` | 类 / 方法 | `name`/`value`、`havingValue`、`matchIfMissing` | 配置值条件 |
| `@ConditionalOnBean` | 类 / 方法 | `value`（类型）、`name` | 存在指定 Bean |
| `@ConditionalOnMissingBean` | 类 / 方法 | `value`（类型）、`name` | 不存在指定 Bean |
| `@ConditionalOnExpression` | 类 / 方法 | `value`（Aviator 表达式数组） | 表达式条件 |

条件注解可叠加，全部满足才生效；工厂方法按字母序稳定扫描。

## 生命周期（`jakarta.annotation`）

| 注解 | 目标 | 关键属性 | 说明 |
| --- | --- | --- | --- |
| `@PostConstruct` | 无参方法 | — | 实例化后执行（Jakarta Annotations 标准注解） |
| `@PreDestroy` | 无参方法 | — | 容器关闭时执行（Jakarta Annotations 标准注解） |

`TenonTypeListener` 对 `@Component` 实例与 `@Bean` 工厂方法返回的对象统一识别这两个标准注解。

## AOP（`org.tenonframework.aop.mark`）

| 注解 | 目标 | 关键属性 | 说明 |
| --- | --- | --- | --- |
| `@Transactional` | 类 / 方法 | `propagation`、`isolation`、`readOnly` | 事务声明 |
| `@RequiresRole` | 类 / 方法 | `value`（角色数组） | 方法级角色鉴权 |
| `@Loggable` | 类 / 方法 | — | 调用日志 |
| `@Order` | 类 / 方法 | `value`（int） | 切面顺序 |

枚举：`Propagation`（`REQUIRED`, `REQUIRES_NEW`, `SUPPORTS`, `MANDATORY`, `NEVER`, `NOT_SUPPORTED`）、`Isolation`（`DEFAULT`, `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, `SERIALIZABLE`）。

自定义切面实现 `AnnotationAdvice`（`org.tenonframework.aop.advice`），配合任意 `@Retention(RUNTIME)` 注解。

## Web 标记（`org.tenonframework.web.mark`）

| 注解 | 目标 | 说明 |
| --- | --- | --- |
| `@Controller` | 类 | 组件 + 路由来源 |
| `@UploadFile` | 参数 | `value` 指定表单字段名，绑定 `UploadedFile` |

## RPC 标记（`org.tenonframework.rpc.mark`、`org.tenonframework.rpc.grpc.mark`）

| 注解 | 目标 | 说明 |
| --- | --- | --- |
| `@Remote` | 接口 | 声明远程服务契约；`value` 为服务名，另有可选 `group` / `version`；`@Remote` 类型字段自动注入代理 |
| `@RemoteMethod` | 方法 | 覆盖单次调用的 `name`、`timeoutMillis` 与 `retries` |
| `@RpcService` | 类 | 组合了 `@Component`；将实现 `@Remote` 接口的 Tenon 组件暴露到内嵌 gRPC 服务端，并在绑定 `ServiceRegistry` 时自动注册 |

## 路由与参数（Jakarta RESTful Web Services 4.0，`jakarta.ws.rs`）

| 注解 | 说明 |
| --- | --- |
| `@Path` | 类级前缀 / 方法级路径 |
| `@GET` / `@POST` / `@PUT` / `@DELETE` / `@PATCH` / `@HEAD` / `@OPTIONS` | HTTP 方法 |
| `@PathParam` | 路径模板参数 |
| `@QueryParam` | 查询参数 |
| `@HeaderParam` | 请求头 |
| `@FormParam` | 表单字段 |

::: warning 不要使用 `javax.ws.rs.*`
框架基于 Jakarta RESTful Web Services 4.0，旧命名空间不会被识别。
:::

## 参数校验（Jakarta Bean Validation 3.0，`jakarta.validation`）

| 注解 | 说明 |
| --- | --- |
| `@Valid` | 级联校验（放在 DTO 参数上） |
| `@NotBlank` / `@NotNull` / `@NotEmpty` | 非空约束 |
| `@Min` / `@Max` / `@DecimalMin` / `@DecimalMax` | 数值范围 |
| `@Size` / `@Pattern` / `@Email` | 字符串约束 |

消息可用 `{key}` 指向 `web.i18n` 消息包，变量由 Hibernate Validator 插值。

## 测试（`org.tenonframework.test.mark`）

| 注解 | 目标 | 关键属性 | 说明 |
| --- | --- | --- | --- |
| `@TenonTest` | 类 | `basePackages`、`properties` | 启用测试上下文，可覆盖配置 |
| `@Stub` | 字段 | — | 用 Mockito mock 替换 Bean |

## JSR-330

| 注解 | 说明 |
| --- | --- |
| `@Inject`（`jakarta.inject` / `com.google.inject`） | 字段 / 构造器 / 方法注入 |

## 快速对照

| 想要 | 用 |
| --- | --- |
| 注册一个 Service | `@Component` |
| 注册第三方库对象 | `@Config` + `@Bean` |
| 按环境创建 Bean | `@ConditionalOnProperty` / `@ConditionalOnExpression` |
| 兜底 Bean | `@ConditionalOnMissingBean` |
| 声明事务 | `@Transactional` |
| 写自定义切面 | 自定义注解 + `AnnotationAdvice` |
| 暴露 HTTP 接口 | `@Controller` + `@Path` + `@GET` |
| 收文件 | `@UploadFile` |
| 校验请求体 | `@Valid` + `jakarta.validation` 约束 |
| 写测试 | `@TenonTest`（+ `@Stub`） |
| 声明远程服务 | `@Remote`（+ `@RemoteMethod`） |
| 通过 gRPC 暴露远程服务 | `@RpcService` |

## 下一步

- [IOC 与依赖注入](/zh/guide/ioc)
- [AOP 与事务](/zh/guide/aop)
- [核心 API 速查](/zh/reference/api)
