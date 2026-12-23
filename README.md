# Tenon Framework

## Overview

Tenon is a lightweight Java application framework built on Guice and Netty 4. It provides JAX-RS style routing, a small IOC container, Guice-based AOP, multi-datasource MyBatis integration and an embedded HTTP server. It does not depend on Spring.

- Java 17 compile baseline, Java 25 runtime, optional virtual threads
- Application bootstrap from a single `config.yml`
- Explicit configuration precedence: test properties, CLI args, JVM properties, environment variables, file values

## Modules

### Framework modules

| Module | Package | Responsibility |
|---|---|---|
| tenon-core | `org.tenonframework.core` | Resource access, conversion, logging adapters, utilities, scoped/thread-local values |
| tenon-log-logback | `org.tenonframework.log` | Logback backend with YAML-driven levels and rolling appenders |
| tenon-ioc | `org.tenonframework.ioc` | Guice-based IOC: component scanning, scopes, lifecycle |
| tenon-context | `org.tenonframework.context` | AppContext, events, environment, i18n |
| tenon-aop | `org.tenonframework.aop` | Guice AOP: transactions, logging, security, custom advice |
| tenon-data-mybatis | `org.tenonframework.data.mybatis` | HikariCP datasources, SqlSessionFactory, mapper beans, transactions |
| tenon-web | `org.tenonframework.web` | JAX-RS style MVC on Netty 4, Request / Response / Context binding |
| tenon-web-cors | `org.tenonframework.web.cors` | CORS preflight and header injection via a pre-routing RequestFilter |
| tenon-web-i18n | `org.tenonframework.web.i18n` | YAML-driven message bundles and per-request locale resolution |
| tenon-web-validator | `org.tenonframework.web.validator` | JSR-303 bean validation of controller arguments with i18n messages |
| tenon-web-static | `org.tenonframework.web.staticres` | Static resource mapping from classpath and file locations |
| tenon-web-security-shiro | `org.tenonframework.web.shiro` | Apache Shiro 3 authentication, authorization and YAML filter chains |
| tenon-test | `org.tenonframework.test` | JUnit 5 / TestNG integration, stubs, HTTP test server |
| tenon-app | `org.tenonframework.app` | Bootstrap: starts the server from `config.yml` |

### Example modules

| Module | Responsibility |
|---|---|
| example-mvc | MVC example with Controller, Service and interceptors |
| example-data-mybatis | MyBatis example with db1/db2 H2 and db3 MySQL |
| example-test-case | Centralized regression tests for both examples |

Dependency direction: `core <- log-logback`, `core <- ioc <- context <- aop / web`; `web-cors`, `web-i18n` and `web-static` depend on `web`; `web-validator` depends on `web` and `web-i18n`; `app` depends on `web` and other framework modules; `test` depends on `context`, `web` and `app`; `example-test-case` depends on both example modules. Optional integration modules (AOP, MyBatis, CORS, I18n, Validator, Static, Shiro) self-register through the `TenonModuleProvider` SPI.

## Development

### Application entry

```java
public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
```

`App.start` scans the package of `Main`, builds the Guice context and starts the embedded server. The `App.start(Main.class)` overload is kept for applications that do not need arguments.

### Components and routes

```java
@Component
public class UserService {
    public User find(long id) { ... }
}

@Controller
@Path("/users")
public class UserController {
    @Inject
    private UserService userService;

    @GET
    @Path("/{id}")
    public User get(@PathParam("id") long id, Context context) {
        return userService.find(id);
    }
}
```

`Context` exposes `request()` and `response()`. Interceptors implement `beforeHandle`, `afterHandle` and `finalProcess`, ordered by `order()`.

Key annotations: `@Component`, `@Config`, `@Bean`, `@ConditionalOnProperty`, `@ConditionalOnBean`, `@ConditionalOnMissingBean`, `@ConditionalOnExpression`, `@Value`, `@Init`, `@Destroy` (ioc.mark); `@Controller` (web.mark); `@Transactional`, `@RequiresRole`, `@Loggable`, `@Order` (aop.mark); Jakarta RESTful Web Services 4.0 route and parameter annotations; JSR-330 `@Inject`.

### Path matching rules

`RequestFilter` and `Interceptor` can declare the URLs they apply to with `pathMatcher()`. It defaults to `null` (apply to every path); when non-null, the default `matches()` delegates directly to `PathMatcher.match(requestPath)`. Build the matcher once and keep it in a field so the rule is not rebuilt per request:

```java
@Component
public class ApiFilter implements RequestFilter {

    private final PathMatcher pathMatcher = PathMatcher.build()
            .include("/api/**", "/admin/**")
            .exclude(List.of("/api/health"));

    @Override
    public PathMatcher pathMatcher() {
        return pathMatcher;
    }

    @Override
    public boolean filter(Context context) {
        // ...
        return true;
    }
}
```

`include` and `exclude` accept both arrays/varargs and collections. Patterns use Ant syntax: `**` matches zero or more segments, `*` and `?` match within one segment. Excludes take precedence over includes, and with no include pattern every path matches. `PathMatcher.antMatch(pattern, path)` is the shared implementation also used by the CORS and static modules.

### Application context layers

`App.start()` returns a read-only `AppContext`: bean lookup, environment, event publishing and message resolution, with no lifecycle methods. Lifecycle operations belong to `ConfigurableAppContext`, held by the bootstrap layer and `TenonServer`:

| Interface | Purpose |
| --- | --- |
| `AppContext` | Read-only services exposed to application code |
| `ConfigurableAppContext` | `refresh()` once at bootstrap and `close()` as the last step of graceful shutdown; extends `AutoCloseable` |

`BeanFactory` is read-only as well, so code holding either interface cannot tear down the container. Do not call `close()` directly; use `TenonServer.stop()` (or the JVM shutdown hook), which drains in-flight requests and stops the Netty event loops first.

### Scoped values

`org.tenonframework.core.thread.ThreadValue` is the single holder for per-request state. On Java 25 and later it creates a JDK `ScopedValue` through reflection (the build baseline is `--release 17`); on Java 17 to 24 it falls back to `ThreadLocal`. `ThreadValue.backend()` reports the active backend.

A Scoped Value is immutable for the duration of its scope, while framework code needs `set` / `remove`, so each scope binds a mutable slot. `HttpHandler` opens such a scope around every business task, and all framework holders — `WebContextHolder`, `RequestScopeContext`, `PlaceholderResolver`, `AbstractTransactionManager`, `SecurityContext` and `SqlSessionContext` — use `ThreadValue`. Values therefore disappear when a request finishes and cannot leak across pooled or virtual threads.

```java
private static final ThreadValue<Context> CURRENT = ThreadValue.newInstance();

ThreadValue.scope().with(CURRENT, context).run(() -> {
    CURRENT.get();                    // "context"
});                                   // binding gone

CURRENT.runWhere(other, task);         // single-holder scope
CURRENT.callWhere(other, callable);    // scope with a result
```

`newInstance()` starts empty; `withInitial(Supplier)` initializes lazily on the first `get()`. `get` / `set` / `remove` / `isBound` keep ThreadLocal-like semantics on both backends, and outside a structured scope Java 25 also uses a ThreadLocal slot, so bootstrap and test code can use the same API. Apache Shiro manages its own `ThreadContext` and is unaffected.

### Lifecycle callbacks

`@Init` runs after a bean is instantiated; `@Destroy` runs when the container closes. Both work on scanned components and on objects returned by `@Bean` factory methods, and both methods must be no-arg. Destroy registries are isolated per application context. Closing the context is idempotent; `TenonServer.stop()` (including the JVM shutdown hook) closes the context automatically, so `@Destroy` fires on normal production shutdown.

### Graceful shutdown

`TenonServer.stop()` shuts down in a fixed order: atomically refuse new requests (HTTP 503) → close the listening channel → wait for in-flight business tasks to finish → then stop the Netty event loops → finally close the application context. Keeping the event loops alive until the business pool has drained guarantees that in-flight handlers can still write their responses. Only after the drain grace period expires are tasks forcefully interrupted. `stop()` is idempotent and safe to call from the shutdown hook and from tests.

All shutdown timeouts are configurable under `app.shutdown` (values in seconds): `drain-timeout-seconds` (default 30, `awaitTermination` before `shutdownNow()`), `force-timeout-seconds` (default 5, `awaitTermination` after `shutdownNow()`), `netty-quiet-period-seconds` (default 0) and `netty-timeout-seconds` (default 10) — the last two are passed to Netty's `shutdownGracefully(quietPeriod, timeout, unit)`. Both kebab-case and camelCase keys are accepted, and the values can be overridden by same-name environment variables, system properties, CLI arguments or `@TenonTest(properties)`.

### Factory beans

```java
@Config
public class AppBeans {
    @Bean("clock")
    public Clock clock() { return new Clock(); }

    @Bean
    @ConditionalOnProperty(name = "app.env", havingValue = "dev")
    public DevService devService() { return new DevService(); }

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public FallbackClock fallbackClock() { return new FallbackClock(); }

    @Bean
    @ConditionalOnExpression("app.env == 'dev'")
    public DevOnlyService devOnlyService() { return new DevOnlyService(); }
}
```

`@Bean` methods on a Tenon component create singleton beans; `@Bean("name")` also registers a named alias. Method parameters are injected from Guice, or resolved from `@Value("${key}")`. Conditions can be declared on a component class or on a `@Bean` method, and all declared conditions must match:

- `@ConditionalOnProperty` matches configuration values, with `havingValue` and `matchIfMissing` support.
- `@ConditionalOnBean` and `@ConditionalOnMissingBean` check bean definitions registered earlier in the container, by type or name.
- `@ConditionalOnExpression` evaluates an Aviator expression at context creation: nested config values (`app.env`), normalized aliases (`app_env`) and placeholders (`'${app.env}' == 'dev'`) are supported.

Factory methods are scanned in a stable alphabetical order so bean-based conditions are deterministic.

### Configuration

`config.yml` is loaded from the classpath:

```yaml
app:
  name: example-mvc
  port: 8080
  env: dev
  biz-threads: 200
  virtual-threads: false
  shutdown:
    drain-timeout-seconds: 30    # wait for in-flight tasks before shutdownNow()
    force-timeout-seconds: 5     # wait after shutdownNow()
    netty-quiet-period-seconds: 0
    netty-timeout-seconds: 10
web:
  multipart:
    enabled: true
    max-file-size: 1MB
    max-request-size: 10MB
  serialization:
    dateFormat: 'yyyy-MM-dd HH:mm:ss'
    timeZone: 'GMT+8'
    dateAsMillisecond: false
    longAsString: false
    boolAsInt: false
    nullStringAsEmpty: false
    nullBoolAsFalse: false
    nullNumberAsZero: false
    nullArrayAsEmpty: false
    nullAsWriteable: false
    enumAsName: false
  cors:
    enabled: true
    allowed-origins: ["https://example.com"]
    allowed-methods: [GET, POST, PUT, DELETE, OPTIONS]
    allowed-headers: [Content-Type, Authorization]
    exposed-headers: [X-Request-Id]
    allow-credentials: false
    max-age: 1800
    path-patterns: ["/api/**"]
  i18n:
    enabled: true
    default-locale: zh-CN
    supported-locales: [zh-CN, en-US]
    locale-param: lang
    locale-header: Accept-Language
    write-content-language: true
    fallback-to-default: true
    resources:
      - classpath:i18n/messages.yml
    messages:
      zh_CN:
        greeting: "你好，{0}"
        welcome: "欢迎使用 Tenon"
      en_US:
        greeting: "Hello, {0}"
        welcome: "Welcome to Tenon"
      # Message keys referenced by JSR-303 constraints; {min}/{value} are interpolated
      # by Hibernate Validator for the active locale.
      # user.name.notblank and user.age.min may be placed under the same locale sections.
  validator:
    enabled: true
    fail-fast: false
    groups: []            # optional validation group class names
  static:
    enabled: true
    path-pattern: /**     # URL prefix served as static content
    cache-seconds: 3600   # 0 disables the Cache-Control header
    locations:
      - classpath:/static/**   # resources directory
      - file:./dist/**         # directory next to the application jar
  security:
    shiro:
      enabled: true
      session-cookie-name: TENONSESSIONID
      session-timeout: 1800000
      users:
        - username: admin
          password: admin123
          roles: [admin]
      roles:
        admin: [user:*, system:*]
      filter-chains:
        /login: anon
        /public/**: anon
        /admin/**: authc, roles[admin]
        /api/**: authc, perms[user:read]
        /**: authc
logging:
  appender:
    console:
      enable: true
      level: INFO
datasource:
  db1:
    main: true
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db1"
    username: sa
    password: ""
    mybatis:
      mapper-packages:
        - com.example.data.mapper
      mapper-locations:
        - classpath:mapper/db1/*.xml
```

String values support `${key}` and `${key:defaultValue}`, including nested placeholders. Scalar leaves can be overridden by same-name external values; dots and dashes become underscores (`app.port` -> `APP_PORT`).

Resolution order: `@TenonTest(properties = ...)` in tests, main method arguments, JVM system properties, environment variables, values in the same file. Only keys already present in `config.yml` are overridden implicitly.

Main arguments accept `--key=value`, `--key value`, `-Dkey=value`, `-Dkey value` and `key=value`.

JSON serialization is configured under `web.serialization` and applied to both request-body binding and controller responses. `dateFormat` and `timeZone` format `Date` and `LocalDateTime`; `dateAsMillisecond: true` switches both to epoch milliseconds instead. `longAsString` writes `long` values as strings, `boolAsInt` writes booleans as `1`/`0`, and `enumAsName: true` writes enum names while the default writes ordinals. By default bean properties with `null` values are omitted. Setting `nullAsWriteable: true` writes all of them, and enabling any `nullStringAsEmpty`, `nullBoolAsFalse`, `nullNumberAsZero` or `nullArrayAsEmpty` switch replaces matching nulls and also makes all bean nulls writable. Kebab-case keys such as `date-format` are accepted as aliases.

### AOP and data access

AOP uses Guice method interception; no bytecode weaver or `-javaagent` is needed. Any runtime-retained annotation can become a pointcut by registering an `AnnotationAdvice` implementation as a component. Interception applies to Guice-managed beans and public/protected non-final instance methods; self-invocation is not intercepted.

Datasources are named under the root `datasource` section. Each datasource has its own HikariCP pool, MyBatis configuration and mapper packages. Mapper beans are routed by their mapper package; `@Transactional` uses the owning datasource of the mapper being called.

SQL can be written in two ways: XML mapper files selected by a per-datasource `mapper-locations` classpath pattern, or `@Select` / `@Insert` / `@Update` / `@Delete` annotations on the mapper interface. The example covers both styles and their coexistence: `UserMapper` (db1) and `ProductMapper` (db3) use XML; `OrderMapper` (db2) mixes them in a single interface — `insert`, `findById`, `findAll` and `deleteById` use annotations, while `findByUser` comes from `mapper/db2/OrderMapper.xml`, so db2 also declares `mapper-locations`. The two styles coexist as long as they define different methods: interfaces are registered first (parsing annotations), then `mapper-locations` XML is loaded, so XML statements with new ids are added normally. Never define the same method twice — annotations are registered first, so an XML statement with the same id is silently ignored and the annotation wins (loading XML before the mapper instead fails with `Mapped Statements collection already contains key ...`). XML additionally provides `resultMap`, `<sql>` fragments and `<include>`; wildcard patterns expand for both directories and jar entries, so the shaded fat jar loads the same XML files as the IDE classpath.

### CORS

Add `tenon-web-cors` to the classpath to enable cross-origin support; it self-registers through the `TenonModuleProvider` SPI. CORS is implemented as a `RequestFilter` that runs on the event loop **before route matching**, so a preflight `OPTIONS` request is answered with `204` even when no controller route exists. Configure it either from `web.cors` in `config.yml` (see the configuration block above) or programmatically by declaring a `@Bean CorsConfiguration`; the `@Bean` takes precedence. `path-patterns` uses Ant-style matching (`/**`, `/api/**`, `/api/*`, exact paths) and defaults to `/**`. An `Allow-Credentials` response echoes the concrete origin instead of `*` (which browsers reject with credentials), and requests without an `Origin` header or with a disallowed origin are left untouched.

### Internationalization

Add `tenon-web-i18n` to the classpath to enable internationalization; it self-registers through the `TenonModuleProvider` SPI. Configure locales, message resources and inline messages under `web.i18n` in `config.yml` (see the configuration block above). Resource files are YAML documents keyed by locale, for example `i18n/messages.yml` with top-level `zh_CN:` and `en_US:` sections; inline `messages` entries take precedence over resource files. String values support the same placeholders and external overrides as `config.yml`. A `@Bean I18nConfiguration` takes precedence over the YAML section.

An `I18nFilter` runs before route matching, resolves the locale from `locale-param` first and then `locale-header` (which may be `Accept-Language`), stores it as a request attribute and writes `Content-Language` by default. Inject `MessageSource` into controllers or services and call `getMessage(key, arguments)`; `{0}`-style patterns are formatted with `MessageFormat`. Missing keys return the key itself, and missing messages in a regional locale fall back to its language bundle and then to the default locale. Request attributes set by filters are now shared across all request views of the same exchange.

### Bean validation

Add `tenon-web-validator` to the classpath to enable JSR-303 (Bean Validation 2.0) support; it self-registers through the `TenonModuleProvider` SPI and pulls in `tenon-web-i18n`. Decorate controller method parameters with standard constraints (`@NotBlank`, `@Min`, `@Valid` on a request-body DTO, and so on). After arguments are resolved and before the controller is invoked, the `Jsr303ArgumentValidator` runs the provider's `ExecutableValidator`; any violations are serialized as HTTP 400 with a stable envelope:

```json
{
  "error": "validation failed",
  "violations": [
    {"field": "create.form.name", "code": "NotBlank", "message": "用户名不能为空", "rejectedValue": ""}
  ]
}
```

Configure `enabled`, `fail-fast` and validation `groups` under `web.validator` in `config.yml` (kebab-case or camelCase keys), or override them with a `@Bean ValidatorConfiguration`, which takes precedence. `fail-fast` limits the response to the first violation. All violations from all registered `ArgumentValidator` beans are collected and returned together.

Constraint messages are resolved for the current request locale. A message such as `@NotBlank(message = "{user.name.notblank}")` is looked up in the `web.i18n` message bundles; `{min}` / `{value}` style variables inside the resolved pattern are then interpolated by Hibernate Validator. Standard keys such as `{jakarta.validation.constraints.NotBlank.message}` and `ValidationMessages.properties` bundles continue to work when no Tenon message is configured. The i18n module contributes a `MessageSource.getMessagePattern(...)` that returns the raw pattern so variables survive formatting.

The web layer owns the `ArgumentValidator` / `ValidationException` / `ValidationError` contracts, so a custom validator can be contributed as a bean without depending on any concrete validation API.

### Static resources

Add `tenon-web-static` to the classpath to serve static files; it self-registers through the `TenonModuleProvider` SPI. It runs as a `RequestFilter` before route matching: when a `GET`/`HEAD` request under `web.static.path-pattern` matches a file in one of the configured `locations`, the file is written as raw bytes (with inferred `Content-Type` and optional `Cache-Control`) and the request is short-circuited. When no file matches, routing continues normally, so controller routes are unaffected.

A location is `classpath:/...` (resources) or `file:...` (filesystem). The trailing `/**` marks a recursive root. For `file:` locations, `./` is resolved against the directory containing the running application jar, so `file:./dist/**` serves `<jar-dir>/dist/`; an absolute path such as `file:/opt/app/dist/**` is also accepted. Paths containing `..` are rejected. Configure under `web.static` in `config.yml` (see example above) or supply a `@Bean StaticConfiguration`, which takes precedence. The optional `cache-seconds` adds `Cache-Control: max-age=<n>`; zero omits it.

### File downloads

Controller methods can return raw bytes or a streamed body instead of JSON. `RawBody` holds a
`byte[]` in memory; `StreamBody` streams from a `Path` or an `InputStream` through Netty's
`ChunkedWriteHandler`, so large files are never buffered in full. Both types live in
`org.tenonframework.web.adapt` and can also be set through `Response.body(...)`; an explicit
body overrides the method return value.

```java
@GET @Path("/report")
public RawBody report() throws Exception {
    return RawBody.download(Files.readAllBytes(path), "报告 2026.pdf");
}

@GET @Path("/export")
public StreamBody export() {
    return StreamBody.of(path, "export.bin");
}
```

Setting a file name adds `Content-Disposition: attachment` with both the ASCII `filename`
fallback and the RFC 5987 `filename*` parameter (UTF-8 percent-encoded), so non-ASCII file names
survive; without a file name the bytes are served inline. `MimeTypes.guess(...)` infers
`Content-Type` from the extension with `application/octet-stream` as fallback. An explicit
`Content-Type` or `Content-Disposition` set through `Response.header(...)` always wins, and
`writeJson` no longer overrides a caller-supplied `Content-Type`.

A `Path` body has a known size and is sent with `Content-Length`; an `InputStream` body uses
chunked transfer encoding. `HEAD` requests get headers only (including `Content-Length` and
`Content-Disposition`) and fall back to the matching `GET` route when no `HEAD` route exists.
Range requests, `ETag` and `Last-Modified` are not implemented yet.

### Apache Shiro security

Add `tenon-web-security-shiro` to the classpath to integrate Apache Shiro 3.0.2; it self-registers through the `TenonModuleProvider` SPI. Configure it under `web.security.shiro` in `config.yml` (the shorter `web.shiro` alias is also accepted), or contribute a `@Bean ShiroConfiguration`, which takes precedence. With no `filter-chains` configured the interceptor is a no-op, so adding the dependency alone does not change existing routes.

Because Tenon runs request filters on the Netty event loop but controllers on a separate business pool, the integration is an `Interceptor` rather than a `RequestFilter`: Shiro's thread-local `Subject` is created and bound on the controller thread, so `SecurityUtils.getSubject()` works in application code, and all `ThreadContext` state is removed afterwards to avoid leaking subjects across pooled threads. Native Shiro sessions are bridged to HTTP with the `session-cookie-name` cookie: login issues a `Set-Cookie` header and later requests rebuild the subject from that session id.

```java
@POST @Path("/login")
public Map<String, Object> login(LoginForm form) {
    SecurityUtils.getSubject().login(new UsernamePasswordToken(form.username, form.password));
    return Collections.singletonMap("status", "ok");
}
```

`users` declares clear-text accounts with `roles` and optional direct `permissions`; `roles` maps a role to its permission strings (Shiro wildcard syntax such as `user:*` works). `filter-chains` is an ordered, first-match-wins map of Ant path patterns to comma-separated rules: `anon`, `authc`, `user`, `guest`, `logout`, `roles[a,b]` and `perms[a,b]`. Denied requests return `401` / `403` with a JSON error, or redirect when `login-url` / `unauthorized-url` is set. `logout` stops the session and expires the cookie.

The YAML realm uses Shiro's `SimpleCredentialsMatcher` for clear-text passwords. For production, contribute a `@Bean Realm`, a `@Bean CredentialsMatcher` or a complete `@Bean SecurityManager` — they take precedence in that order. Native sessions are in-memory (`MemorySessionDAO`); plug in a distributed `SessionDAO` through a custom `SecurityManager` for clustered deployments. As an interceptor, the chains apply to matched controller routes only, not to static resources served by `RequestFilter` short-circuits.

## Testing

All example tests are in `examples/example-test-case`.

- **Service tests**: `@TenonTest` with the JUnit 5 `TenonExtension`; dependencies are injected by Guice and `@Stub` fields are replaced by Mockito mocks.
- **Scoped values**: `ThreadValueTest` covers both backends, `withInitial`, nested `runWhere`, `callWhere` failures, `scope` isolation, thread isolation and pool reuse without leaks; the suite also passes on JDK 17 with the ThreadLocal backend.
- **HTTP tests**: `TenonHttpServer` starts a real Netty server on a random port and provides simple request helpers.
- **Configuration overrides**: `@TenonTest(properties = {"app.port=19090"})` overrides `config.yml` for that test context and is restored afterwards.
- **Factory beans**: `BeanFactoryTest` covers `@Bean` creation, named aliases, `@Value` parameters and all four conditional annotations, including class-level and skip paths.
- **Serialization**: `SerializationConfigTest` covers date, number, boolean, enum and null switches; `SerializationHttpTest` proves that `web.serialization` overrides reach a real HTTP response.
- **Internationalization**: `I18nConfigFileTest` covers YAML settings, inline and external messages, locale parameters, `Accept-Language` and fallback; `I18nBeanConfigTest` verifies `@Bean I18nConfiguration` precedence and SPI filter registration.
- **Bean validation**: `ValidatorConfigFileTest` checks `web.validator` settings, HTTP 400 responses, all violations and localized messages for both locales; `ValidatorBeanConfigTest` verifies `@Bean ValidatorConfiguration` precedence and fail-fast behavior.
- **Static resources**: `StaticConfigFileTest` covers classpath locations, content types, cache headers, nested files, fall-through to controller routes, HEAD requests and path traversal protection; `StaticBeanConfigTest` verifies `@Bean StaticConfiguration` precedence and `file:` locations.
- **File downloads**: `DownloadHttpTest` covers raw bytes, streamed files, chunked encoding, non-ASCII file names, explicit bodies, custom content types and HEAD headers; `DownloadBodyTest` checks MIME inference, header encoding and body metadata.
- **Shiro security**: `ShiroConfigTest` covers YAML loading, chain rule parsing, permission resolution and `@Bean` precedence; `ShiroHttpTest` verifies login sessions, cookie bridging, `authc` / `roles` / `perms` / `logout` chains and subject visibility over real HTTP; `ShiroBeanConfigTest` verifies `@Bean ShiroConfiguration` precedence in a live server.
- **XML mappers**: `XmlMapperTest` checks that `mapper-locations` statements are registered per datasource (including db2's `findByUser`), isolated from other datasources and executable.
- **Annotation mappers**: `AnnotationMapperTest` covers the four annotation statements of `OrderMapper`, their execution, and an annotation-insert → XML-query round trip proving both styles coexist in one interface.

The module uses a shared `src/test/resources/config.yml` that merges the settings of both example applications. `ClassPathScanner` supports both directory and jar resources, so tests work with reactor outputs and installed jars alike.

```bash
mvn test
mvn -pl examples/example-test-case test
```

`TenonServer` also provides `startAsync()`, `boundPort()` and `stop()` for tests that manage the server lifecycle.

## Build

Compile with JDK 17 (`--release 17`) and Maven 3.8+. Java 25 is the recommended runtime; Java 17 and 21 also run with virtual threads disabled. Virtual threads require Java 21+ and are enabled with `app.virtual-threads: true`.

```bash
export JAVA_HOME=/path/to/jdk17
mvn clean install
```

Modules are built automatically in dependency order. `mvn package` additionally produces a self-contained fat jar (`*-all.jar`) for the runnable examples through the Maven Shade Plugin; the primary artifact remains a thin jar so dependent modules are unaffected.

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
```

The embedded server binds the port configured in `config.yml`. Shade merges `META-INF/services` descriptors, so the Guice AOP and MyBatis module providers stay active inside the fat jar.
