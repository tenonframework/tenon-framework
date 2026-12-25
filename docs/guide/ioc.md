# IOC and dependency injection

Tenon's container is based on **Guice 7** and JSR-330. Core types live in `org.tenonframework.ioc`:

- `ClassPathScanner`: scans class resources in directories and jars
- `TenonModule`: binds scan results into Guice
- `BeanFactory` / `GuiceBeanFactory`: read-only bean lookup
- `TenonTypeListener`: `@PostConstruct` / `@PreDestroy` lifecycle
- `ConditionEvaluator` + `BeanRegistry`: conditional wiring

## Component markers

| Annotation | Target | Purpose |
| --- | --- | --- |
| `@Component("name")` | Class | Register a singleton bean; `value` can be its name |
| `@Controller` | Class | Component + recognized by `ResourceScanner` as a route source |
| `@Config` | Class | Configuration class whose `@Bean` methods are scanned |
| `@Bean("name")` | Method | Factory method creating a singleton; `value` also registers a named alias |
| `@Value("${key}")` | Field / parameter / method | Inject a resolved config value |
| `@PostConstruct` | No-arg method | Run after instantiation |
| `@PreDestroy` | No-arg method | Run when the container closes |
| `@RequestScope` | Class / method | Request scope |
| `@Inject` (JSR-330) | Field / constructor / method | Guice injection point |

```java
@Component
public class UserService {
    @Value("${app.name}")
    private String appName;

    @PostConstruct
    public void init() { /* after instantiation */ }

    @PreDestroy
    public void destroy() { /* on container close */ }
}
```

::: tip Component scan root
The scan root is the package of the entry class in `App.start(Main.class)`. All components must be in that package or a subpackage. `ClassPathScanner` handles both directories and jar resources, so running tests against reactor output or installed jars discovers components too.
:::

## @Bean factory methods

```java
@Config
public class AppBeans {

    @Bean("clock")
    public Clock clock() { return new Clock(); }

    @Bean
    public Greeter greeter(@Value("${app.name}") String appName, Clock clock) {
        return new Greeter(appName, clock);
    }
}
```

Rules:

- The declaring class must be a scanned component (usually `@Config`).
- The returned object is registered as a singleton; `@Bean("clock")` also registers a named alias usable via `getBean("clock")`.
- Parameters are injected by Guice first; parameters with `@Value` are resolved from configuration.
- Factory methods are scanned in **stable alphabetical order**, so conditions depending on "previously registered beans" are predictable.
- `@PostConstruct` / `@PreDestroy` also apply to `@Bean` return values; the destruction registry is isolated per application context.

## Conditional wiring

Four annotations can be placed on **component classes** or **`@Bean` methods**; all conditions declared at one site must match.

### @ConditionalOnProperty

```java
@Bean
@ConditionalOnProperty(name = "app.env", havingValue = "dev")
public DevService devService() { return new DevService(); }

@Bean
@ConditionalOnProperty(name = "feature.cache", matchIfMissing = true)
public CacheService cacheService() { return new CacheService(); }
```

- Properties are looked up by dotted path, normalized aliases (dots/dashes → underscores) and uppercase aliases.
- When `havingValue` is empty, any value other than `false` matches.
- `matchIfMissing = true` means a missing property also matches.

### @ConditionalOnBean / @ConditionalOnMissingBean

```java
@Bean
@ConditionalOnMissingBean(Clock.class)
public FallbackClock fallbackClock() { return new FallbackClock(); }

@Bean
@ConditionalOnBean(name = "clock")
public ClockReporter reporter() { return new ClockReporter(); }
```

These check bean definitions **registered earlier** in the container (by type or name). Combined with the stable factory method order, you can express "override if present, fall back if absent" logic.

### @ConditionalOnExpression

```java
@Bean
@ConditionalOnExpression("app.env == 'dev'")
public DevOnlyService devOnlyService() { return new DevOnlyService(); }
```

Evaluated with **Aviator** at context creation, supporting:

- Nested config values: `app.env`
- Normalized aliases: `app_env`
- Placeholders: `'${app.env}' == 'dev'`

## Lifecycle

```text
Scan components → evaluate conditions → Guice bindings → refresh()
   → instantiate → TenonTypeListener fires @PostConstruct
   → application runs
   → TenonServer.stop() → close() → @PreDestroy (idempotent)
```

| Point | Detail |
| --- | --- |
| `@PostConstruct` / `@PreDestroy` methods must be no-arg | Methods with parameters are ignored or cause an error |
| Closing is idempotent | Multiple `close()` calls fire destruction only once |
| Shutdown order | Stop the server and drain requests first, then close the context, so services are still usable in `@PreDestroy` |
| Business code must not call `close()` | `AppContext` / `BeanFactory` are read-only interfaces with no lifecycle methods |

## Request scope

```java
@Component
@RequestScope
public class RequestTrace {
    private final String id = UUID.randomUUID().toString();
    public String id() { return id; }
}
```

`RequestScopeContext` stores the per-request Guice scope map in a `ThreadValue`; `HttpHandler` calls `RequestScopeContext.end()` when the business task finishes, so state does not bleed across requests when threads are pooled.

## Getting beans

```java
@Inject private AppContext appContext;

UserService service = appContext.getBean(UserService.class);
Clock clock = (Clock) appContext.getBean("clock");
List<RequestFilter> filters = appContext.getBeansOfType(RequestFilter.class);
boolean has = appContext.containsBean("clock");
```

`BeanFactory` is read-only and has no `close()`.

## Custom modules (SPI)

Guice modules outside the framework can be registered via `META-INF/services/org.tenonframework.ioc.bind.TenonModuleProvider`:

```java
public class MyModuleProvider implements TenonModuleProvider {
    @Override public Module getModule() { return new MyGuiceModule(); }
    @Override public int order() { return 60; }
}
```

`App` uses `ServiceLoader` and assembles them in ascending `order()`. Built-in orders: CORS 50, AOP 50, i18n 51, Validator 52, Static 53, Shiro 54, MyBatis 100. See [Extension overview](/guide/extensions/).

## Common pitfalls

| Symptom | Cause |
| --- | --- |
| `@Inject` field is null | Class is not a Guice-managed bean, or the instance was created with `new` |
| AOP / transaction does not apply on self-invocation | Guice method interception only applies to calls through the proxy, see [AOP](/guide/aop) |
| Conditional results are unstable | Depends on beans outside the scan order; factory methods are already stably ordered |
| `@PreDestroy` never fires | Direct `System.exit` or kill -9, bypassing the shutdown hook / `TenonServer.stop()` |

## Next steps

- [Application context](/guide/app-context)
- [AOP and transactions](/guide/aop)
- [Annotations](/reference/annotations)
