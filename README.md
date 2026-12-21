# Tenon Framework

A lightweight application framework built on Guice + AspectJ + Netty.

## Module Structure

| Module | Package | Responsibility |
|---|---|---|
| tenon-core | `org.tenonframework.core` | Resource access / type conversion / logging adapters / utilities |
| tenon-log-logback | `org.tenonframework.log` | Logback backend: YAML-driven logger levels and rolling appenders |
| tenon-ioc | `org.tenonframework.ioc` | IOC core (Guice): component scanning, scopes, lifecycle |
| tenon-context | `org.tenonframework.context` | AppContext, events, i18n, environment, JNDI |
| tenon-aop | `org.tenonframework.aop` | AOP (AspectJ CTW): transactions / logging / security |
| tenon-data-mybatis | `org.tenonframework.data.mybatis` | MyBatis integration: HikariCP datasource, SqlSessionFactory, mapper beans, transactions |
| tenon-web | `org.tenonframework.web` | Web server (JAX-RS 2 + Netty 4) with Request / Response / Context binding |
| tenon-test | `org.tenonframework.test` | JUnit 5 / TestNG integration and mocking |
| tenon-app | `org.tenonframework.app` | Bootstrap: starts the server from `config.yml` via `App.start(Class)` |

Examples (Maven modules under `examples/`):
| Module | Responsibility |
|---|---|
| example-mvc | MVC example (Main + Controller + Service) bootstrapped by `tenon-app` |
| example-data-mybatis | MyBatis + H2 example (mapper injection and `@Transactional` rollback) |

Dependency direction: `core ← log-logback` and `core ← ioc ← context ← aop / web`, with `test` depending on `context`, and `app` depending on `web` (+ `log-logback` / `ioc` / `context` / `core`).

## Annotation System (Final Convention)

Tenon-defined annotations:
- `@Component` (component marker, `org.tenonframework.ioc.mark`)
- `@Config`, `@Init`, `@Destroy` (`ioc.mark`)
- `@TenonTest` (`test.mark`)

Annotations that keep Spring-style names but are defined by Tenon itself (to eliminate the Spring jar dependency):
- `@Bean`, `@Value`, `@RequestScope` (`ioc.mark`)
- `@Transactional`, `@Order`, `@Loggable`, `@RequiresRole`, `@Wirable` (`aop.mark`)
- `@Controller` (`web.mark`)

Retained JSR standard annotations: `@Inject` (JSR-330), `@Path` / `@GET` / `@POST` / `@PathParam` / `@QueryParam` (JAX-RS 2.1), and Guice's native `@Singleton`.

Scope and component marking are orthogonal: `@Component` only marks a component, while `@Singleton` / `@RequestScope` determine its lifecycle.

## Key Design Decisions (All Recommended Options Adopted)

1. AOP weaving: CTW (compile-time weaving). The `aspectj-maven-plugin` weaves aspects with `ajc` at build time; no runtime `-javaagent` is required.
2. Transaction boundary: a self-built `TransactionManager` SPI (with the `AbstractTransactionManager` template). To connect a data source, implement `doBegin` / `doCommit` / `doRollback`.
3. Context access from the web layer: bridged through the static `AppContextHolder`; aspects and handlers obtain the AppContext through it.
4. `@RequestScope`: the scanner recognizes and registers a custom Guice Scope; request entry/exit is managed by `RequestScopeContext.begin()` / `end()`.
5. Singleton loading: lazy by default (`Scopes.SINGLETON`); hot beans can be switched to `asEagerSingleton()`.
6. MVC: pure JSON API plus lightweight views (`ModelAndView`).
7. JAX-RS: a common annotation subset (Path / Verb / Param / Consumes / Produces).

## Building

Build with JDK 17 (compiled with `--release 17`) and Maven 3.8+. Java 25 LTS is the recommended
runtime baseline; Java 17 and 21 also run when virtual threads are disabled.

```bash
export JAVA_HOME=/Users/thc/dev/jdk17/Contents/Home
mvn clean install -DskipTests

# Run with Java 25 LTS (the compiled artifacts remain Java 17 bytecode)
export JAVA_HOME=/Users/thc/dev/jdk25/Contents/Home
```

Modules are built automatically in dependency order.

## Runtime and virtual threads

Business logic runs on an isolated executor. By default it uses a fixed platform thread pool
sized by `app.biz-threads`. When `app.virtual-threads` is `true` (Java 21+ runtime required),
business tasks run on virtual threads and `app.biz-threads` becomes a `Semaphore` concurrency
limit, preserving backpressure for databases and downstream services. Netty event loops remain
platform threads because Netty I/O is already non-blocking.

Request context and request scope still use `ThreadLocal`; they are cleared in a `finally` block
on every request. Scoped Values can be introduced later without changing the deployment model.

## Quick Start

Add `src/main/resources/config.yml`:

```yaml
app:
  name: example-mvc
  port: 8080
  env: dev
  biz-threads: 200
  virtual-threads: false

web:
  multipart:
    enabled: true
    max-file-size: 1MB
    max-request-size: 10MB
    file-size-threshold: 0
    location: /tmp/tenon-upload

logging:
  logger:
    "root":
      level: INFO
    "com.zaxxer.hikari":
      level: WARN
  appender:
    console:
      level: INFO
      enable: true
    file:
      name: "logs/${app.name}"
      level: INFO
      enable: true
      extension: ".log"
      maxFileSize: "10 MB"
      maxHistory: "7"
```

Define a component and a controller, then start with a single main class:

```java
@Component
public class UserService { /* ... */ }

@Controller
@Path("/users")
public class UserController {
    @Inject
    public UserController(UserService userService) { /* ... */ }

    @GET
    @Path("/{id}")
    public User get(@PathParam("id") long id) { /* ... */ }
}

public class Main {
    public static void main(String[] args) {
        App.start(Main.class);
    }
}
```

`App.start(Main.class, args)` reads `config.yml`, scans the package of `Main` for components,
refreshes the AppContext and starts the embedded Netty server. The old
`App.start(Main.class)` overload is kept for applications that do not need command line arguments.
A complete runnable example lives in `examples/example-mvc` (run its `com.example.mvc.Main`).

### Configuration placeholders

Every string value in `config.yml` supports `${key}` and `${key:defaultValue}`. Keys are resolved
in this order: main method arguments, JVM system properties, environment variables (exact name
first, then the normalized `DB_HOST` form for `db.host`), and scalar values declared elsewhere in
the same file. Defaults may be empty (`${key:}`) and may contain nested placeholders. Unresolved
keys without a default are left unchanged.

```yaml
app:
  name: ${APP_NAME:example-mvc}
  port: ${APP_PORT:8080}
datasource:
  db1:
    password: ${DB1_PASSWORD:}
```

The same resolution is applied to the `app`, `web`, `logging` and root-level `datasource` sections,
so file paths, datasource URLs, credentials and mapper packages can all be externalized.

Scalar leaves without placeholders are also overridden implicitly by same-name external values.
For example, `app.port: 8080` becomes `9090` when `APP_PORT=9090` is set. Dots and dashes in the
dotted path are normalized to underscores (`web.multipart.max-file-size` becomes
`WEB_MULTIPART_MAX_FILE_SIZE`). Main method arguments take precedence over system properties and
environment variables, and overridden values are converted back to the original scalar type when
possible. Only keys already present in `config.yml` are overridden.

Main method arguments accept `--key=value`, `--key value`, `-Dkey=value`, `-Dkey value` and
`key=value` forms. A key without a value is treated as `true`.

```bash
java -jar app.jar --app.port=9090 --app.name demo --datasource.db1.password secret
```

## Logging

`tenon-app` applies the optional `logging` block before the container starts. `logger.root.level`
sets the root level, each additional `logger` entry sets a named logger level, and `appender.console`
/ `appender.file` control the enabled appenders and their threshold levels. The file appender uses
`name` + `extension` for the active file, rotates on `maxFileSize`, keeps `maxHistory` files, and
resolves `${app.name}` from the `app` section. Without a `logging` block only the console appender
at `INFO` is active; with no `file` section no log file is created.

Obtain a logger through the backend-neutral facade:

```java
private static final Log LOG = LogFactory.getLog(MyService.class);
```

The facade is provided by `tenon-core` and delegates to Logback at runtime through
`tenon-log-logback`.

## Web Context

Controller methods can declare `Context`, `Request` and `Response` parameters. Tenon binds the
current exchange by type, and `Context.current()` returns the active context anywhere on the
request thread. `Context` exposes the current request and response through `request()` and
`response()`:

```java
@GET
@Path("/{id}")
public User get(@PathParam("id") long id, Context ctx, Request request, Response response) {
    Context ctx2 = Context.current(); // ctx == ctx2
    response.header("X-Request-Id", request.pathParam("id"));
    return userService.find(id);
}
```

`Request` exposes the method, path, query parameters, headers, path parameters, raw body and
request-scoped attributes, plus HTTP metadata: `uri()` (full URI with query string),
`protocol()` (e.g. `HTTP/1.1`), `contentType()`, `remoteAddress()`, `realIp()`, `cookies()`,
`stream()` (a fresh, repeatable `InputStream` over the raw body bytes) and the
`isGet()` / `isPost()` helpers. `realIp()` resolves the client IP from proxy headers
(`X-Forwarded-For`, `X-Real-IP`, ...) and falls back to the socket address. `Response.status(int)`, `Response.header(...)` and
`Response.body(...)` shape the outgoing response; an explicit body overrides the method return value.

## File Upload

`multipart/form-data` uploads are parsed by Netty's post request decoder. Parsing is deferred
until a form field or file accessor is called, so requests that do not use uploads create no
temporary files. Multipart requests do not build a decoded body string. Temporary files are
removed after the request, including 404 and rejected requests.

Uploads are configured under `web.multipart`:

```yaml
web:
  multipart:
    enabled: true                # accept uploads, default true
    max-file-size: 1MB           # one file, default 1MB
    max-request-size: 10MB       # total uploaded files, default 10MB
    file-size-threshold: 0       # spool threshold, default 0 (all files on disk)
    location: /tmp/tenon-upload  # temporary directory
```

`max-request-size` is also applied to the Netty request aggregator. A file over `max-file-size`
or files totaling over `max-request-size` are rejected with HTTP 413; multipart requests received
while `enabled` is `false` are rejected with HTTP 400.

A controller can receive a file either through `@UploadFile` parameter binding or through the
`Request` accessors:

```java
@POST
@Path("/upload")
public Object upload(@UploadFile("file") UploadedFile file, Request request) {
    String note = request.formField("note");
    try (InputStream in = file.inputStream()) {
        byte[] content = in.readAllBytes();
    }
    file.transferTo(new File("/data/" + file.originalName()));
    return Collections.singletonMap("size", file.size());
}
```

`Request` also exposes `isMultipart()`, `formFields()`, `formField(name)`, `files()`,
`files(name)` and `file(name)`. `UploadedFile` provides `name()`, `originalName()`,
`contentType()`, `size()`, `bytes()`, `inputStream()`, `transferTo(File)` and `delete()`.
Use `inputStream()` or `transferTo(File)` for large files; `bytes()` reads the whole file into memory.
A `List<UploadedFile>` parameter annotated with `@UploadFile` receives every file under that field.

## Interceptors

Interceptors wrap the controller invocation on the request thread. Implement `Interceptor` and
mark it `@Component`; Tenon discovers beans by type and applies them in ascending `order()`:

```java
@Component
public class AuthInterceptor implements Interceptor {
    public boolean matches(Context context, Route route) {
        return route.getPath().startsWith("/users/secure");
    }
    public boolean beforeHandle(Context context, Route route) {
        if (context.request().header("X-Auth-Token") == null) {
            context.response().status(401);
            context.response().body(Collections.singletonMap("error", "unauthorized"));
            return false; // short-circuit, skip controller
        }
        return true;
    }
    public int order() { return 20; }
}
```

Hooks: `matches` filters per request, `beforeHandle` runs forward (returning `false` short-circuits),
`afterHandle` runs in reverse after a successful invocation, and `finalProcess` always runs in
reverse in a finally block, receiving the error or `null`. All hooks take `Context`, so request and
response are reached through `context.request()` and `context.response()`.

## MyBatis Integration

`tenon-data-mybatis` is an optional module. Add it to the classpath and configure named datasources
at the root of `config.yml`; the integration is discovered automatically through a
`TenonModuleProvider` SPI, so `tenon-app` has no compile-time dependency on it.

```yaml
datasource:
  db1:
    main: true
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db1;DB_CLOSE_DELAY=-1;INIT=CREATE TABLE IF NOT EXISTS users(id BIGINT PRIMARY KEY, name VARCHAR(100))"
    username: sa
    password: ""
    pool-name: tenon-db1-pool
    maximum-pool-size: 10
    minimum-idle: 2
    mybatis:
      enabled: true
      map-underscore-to-camel-case: true
      mapper-packages:
        - com.example.data.mapper
  db2:
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db2;DB_CLOSE_DELAY=-1;INIT=CREATE TABLE IF NOT EXISTS orders(id BIGINT PRIMARY KEY, user_id BIGINT, amount DECIMAL(10,2), status VARCHAR(30))"
    pool-name: tenon-db2-pool
    mybatis:
      enabled: true
      map-underscore-to-camel-case: true
      mapper-packages:
        - com.example.data.mapper2
  db3:
    driver: com.mysql.cj.jdbc.Driver
    url: "jdbc:mysql://127.0.0.1:3306/tenon?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
    username: root
    password: "12345678"
    pool-name: tenon-db3-mysql-pool
    maximum-pool-size: 5
    minimum-idle: 1
    mybatis:
      enabled: true
      map-underscore-to-camel-case: true
      mapper-packages:
        - com.example.data.mapper3
```

Each entry owns its HikariCP pool and `SqlSessionFactory`, and can point at a completely different
schema or even a different database product. `main: true` selects the primary datasource; when it is
absent the first active entry is primary. The `mapper-packages` of each datasource decides which
mapper beans are bound to it: a mapper is bound to the datasource that declares its package. In the
example above `UserMapper` (`com.example.data.mapper`) routes to db1's H2 `users` table, `OrderMapper`
(`com.example.data.mapper2`) routes to db2's H2 `orders` table, and `ProductMapper`
(`com.example.data.mapper3`) routes to db3's MySQL `products` table. When the same mapper package is
declared by several datasources, it is bound to the primary one when possible, otherwise the first
declaration wins.

Add the matching JDBC driver to the application module (the framework core does not bundle any
driver). The example uses H2 for db1/db2 and `com.mysql:mysql-connector-j` for db3.

What the module contributes:

- One HikariCP `DataSource` and one `SqlSessionFactory` for each active datasource.
- `DataSourceRegistry` and `SqlSessionFactoryRegistry` beans for access by datasource name.
- Primary `DataSource` and `SqlSessionFactory` Guice bindings for single-datasource code.
- Mapper interfaces registered as Guice beans; each call uses its datasource's transactional session
  when one is active, otherwise a short-lived auto-commit session.
- A `TransactionManager` bound to the tenon-aop SPI, so `@Transactional` drives MyBatis transactions
  (commit / rollback / isolation / read-only) on every active datasource. `REQUIRES_NEW` suspends and
  restores outer sessions. Each datasource is committed independently; this is not XA.

Inject a mapper directly or use declarative transactions on a service:

```java
@Component
public class UserService {
    @Inject private UserMapper userMapper;

    @Transactional
    public int save(User user) {
        return userMapper.insert(user);
    }
}
```

The `example-data-mybatis` module provides a runnable three-datasource demo. db1 stores `users` in H2
(`/data/users`), db2 stores `orders` in H2 (`/data/orders`), and db3 stores `products` in MySQL
(`/data/products`) — each with a different schema. Injecting each mapper routes to its owning
datasource automatically, so `ProductService` only needs an `@Inject ProductMapper` and
`@Transactional` — no manual session selection. The demo also exposes a registry endpoint
(`GET /data/users/sources`) and forced-rollback endpoints for all three datasources.

## Custom Annotation AOP

AOP uses AspectJ compile-time weaving (CTW). Aspects are woven into the business classes by `ajc`
during the build, so the application starts with a plain JVM and needs no `-javaagent`:

```bash
java -cp ... com.example.mvc.Main
```

To enable weaving in your own module, apply the `aspectj-maven-plugin` and list `tenon-aop` as an
aspect library (see `examples/example-mvc/pom.xml`). Only classes compiled by `ajc` in that module
are woven; dependencies on the classpath are not re-woven.

`tenon-aop` ships a generic `AnnotationDrivenAspect`. Any runtime-retained annotation can be used as
a pointcut by registering an `AnnotationAdvice` for it. Mark the advice `@Component` so the Tenon
container discovers it, or expose it through `META-INF/services/org.tenonframework.aop.advice.AnnotationAdvice`:

```java
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit { String value() default ""; }

@Component
public class AuditAdvice implements AnnotationAdvice<Audit> {
    public Class<Audit> annotationType() { return Audit.class; }
    public Object around(ProceedingJoinPoint point, Audit annotation) throws Throwable {
        System.out.println("audit " + annotation.value());
        return point.proceed(); // continue the chain
    }
    public int order() { return 20; }
}
```

The annotation may be placed on a method or on a class. Several advices are invoked in ascending
`order()`; each one must call `proceed()` to continue. The built-in `@Transactional`,
`@RequiresRole` and `@Loggable` aspects keep their own fixed pointcuts and are woven the same way
at build time. See `example-mvc` for a working `@Audit` annotation and advice.

## Known Skeleton Items to Extend

The following are deliberate simplifications made to keep the skeleton compilable; they need to be completed for production use:

1. Method-level `@Bean` component binding (provider methods) is not yet implemented in `TenonModule`.
2. The `percflow` construction interception in `TenonBeanConfigurerAspect` should be implemented as a `.aj` file under `src/main/aspect` and compiled with ajc.
3. `ClassPathScanner` only scans file directories, not classes inside jars.
4. The `REQUIRES_NEW` suspension logic in `AbstractTransactionManager` is simplified and does not save suspended resources.
5. The Environment integration for `@Value` field injection is not yet implemented in the lifecycle listener.
