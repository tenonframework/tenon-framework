# Annotations

## IOC (`org.tenonframework.ioc.mark`)

| Annotation | Target | Key attributes | Description |
| --- | --- | --- | --- |
| `@Component` | Class | `value` | Singleton bean |
| `@Config` | Class | — | Configuration class; scans its `@Bean` methods |
| `@Bean` | Method | `value` (alias) | Factory method creating a singleton |
| `@Value` | Field / parameter / method | `value` (`${key}`) | Inject a config value |
| `@RequestScope` | Class / method | — | Request scope |
| `@ConditionalOnProperty` | Class / method | `name`/`value`, `havingValue`, `matchIfMissing` | Config value condition |
| `@ConditionalOnBean` | Class / method | `value` (types), `name` | Specified bean exists |
| `@ConditionalOnMissingBean` | Class / method | `value` (types), `name` | Specified bean absent |
| `@ConditionalOnExpression` | Class / method | `value` (Aviator expression array) | Expression condition |

Condition annotations can stack; all must match. Factory methods are scanned in stable alphabetical order.

## Lifecycle (`jakarta.annotation`)

| Annotation | Target | Key attributes | Description |
| --- | --- | --- | --- |
| `@PostConstruct` | No-arg method | — | Run after instantiation (Jakarta Annotations) |
| `@PreDestroy` | No-arg method | — | Run on container close (Jakarta Annotations) |

`TenonTypeListener` detects these standard annotations on both `@Component` instances and `@Bean` factory results.

## AOP (`org.tenonframework.aop.mark`)

| Annotation | Target | Key attributes | Description |
| --- | --- | --- | --- |
| `@Transactional` | Class / method | `propagation`, `isolation`, `readOnly` | Transaction declaration |
| `@RequiresRole` | Class / method | `value` (role array) | Method-level role check |
| `@Loggable` | Class / method | — | Invocation logging |
| `@Order` | Class / method | `value` (int) | Advice order |

Enums: `Propagation` (`REQUIRED`, `REQUIRES_NEW`, `SUPPORTS`, `MANDATORY`, `NEVER`, `NOT_SUPPORTED`), `Isolation` (`DEFAULT`, `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, `SERIALIZABLE`).

Custom aspects implement `AnnotationAdvice` (`org.tenonframework.aop.advice`) with any `@Retention(RUNTIME)` annotation.

## Web markers (`org.tenonframework.web.mark`)

| Annotation | Target | Description |
| --- | --- | --- |
| `@Controller` | Class | Component + route source |
| `@UploadFile` | Parameter | `value` names the form field, binds `UploadedFile` |

## RPC markers (`org.tenonframework.rpc.mark`, `org.tenonframework.rpc.grpc.mark`)

| Annotation | Target | Description |
| --- | --- | --- |
| `@Remote` | Interface | Marks a remote service contract; `value` is the service name, plus optional `group` and `version`; proxies are injected into `@Remote`-typed fields |
| `@RemoteMethod` | Method | Overrides `name`, `timeoutMillis` and `retries` for one remote call |
| `@RpcService` | Class | Meta-annotated with `@Component`; exposes a Tenon component implementing `@Remote` interfaces through the embedded gRPC server and registers it in `ServiceRegistry` when bound |

## Routing and parameters (Jakarta RESTful Web Services 4.0, `jakarta.ws.rs`)

| Annotation | Description |
| --- | --- |
| `@Path` | Class-level prefix / method-level path |
| `@GET` / `@POST` / `@PUT` / `@DELETE` / `@PATCH` / `@HEAD` / `@OPTIONS` | HTTP method |
| `@PathParam` | Path template parameter |
| `@QueryParam` | Query parameter |
| `@HeaderParam` | Request header |
| `@FormParam` | Form field |

::: warning Do not use `javax.ws.rs.*`
The framework targets Jakarta RESTful Web Services 4.0; the legacy namespace is not recognized.
:::

## Validation (Jakarta Bean Validation 3.0, `jakarta.validation`)

| Annotation | Description |
| --- | --- |
| `@Valid` | Cascading validation (on DTO parameters) |
| `@NotBlank` / `@NotNull` / `@NotEmpty` | Non-empty constraints |
| `@Min` / `@Max` / `@DecimalMin` / `@DecimalMax` | Numeric ranges |
| `@Size` / `@Pattern` / `@Email` | String constraints |

Messages can use `{key}` pointing into the `web.i18n` bundle, with variables interpolated by Hibernate Validator.

## Testing (`org.tenonframework.test.mark`)

| Annotation | Target | Key attributes | Description |
| --- | --- | --- | --- |
| `@TenonTest` | Class | `basePackages`, `properties` | Enable test context, config overrides |
| `@Stub` | Field | — | Replace a bean with a Mockito mock |

## JSR-330

| Annotation | Description |
| --- | --- |
| `@Inject` (`jakarta.inject` / `com.google.inject`) | Field / constructor / method injection |

## Quick lookup

| Want to | Use |
| --- | --- |
| Register a service | `@Component` |
| Register a third-party object | `@Config` + `@Bean` |
| Create a bean per environment | `@ConditionalOnProperty` / `@ConditionalOnExpression` |
| Fallback bean | `@ConditionalOnMissingBean` |
| Declare a transaction | `@Transactional` |
| Write a custom aspect | Custom annotation + `AnnotationAdvice` |
| Expose an HTTP endpoint | `@Controller` + `@Path` + `@GET` |
| Receive a file | `@UploadFile` |
| Validate a request body | `@Valid` + `jakarta.validation` constraints |
| Write a test | `@TenonTest` (+ `@Stub`) |
| Declare a remote service | `@Remote` (+ `@RemoteMethod`) |
| Expose a remote service via gRPC | `@RpcService` |

## Next steps

- [IOC and DI](/guide/ioc)
- [AOP and transactions](/guide/aop)
- [Core API](/reference/api)
