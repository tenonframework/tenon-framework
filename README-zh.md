# Tenon Framework

一个基于 Guice + AspectJ + Netty 的轻量级应用框架。

## 模块结构

| 模块 | 包 | 职责 |
|---|---|---|
| tenon-core | `org.tenonframework.core` | 资源访问 / 类型转换 / 日志适配 / 工具类 |
| tenon-log-logback | `org.tenonframework.log` | Logback 后端：YAML 驱动的日志级别与滚动文件 |
| tenon-ioc | `org.tenonframework.ioc` | IOC 核心（Guice），构件扫描、作用域、生命周期 |
| tenon-context | `org.tenonframework.context` | AppContext、事件、i18n、环境、JNDI |
| tenon-aop | `org.tenonframework.aop` | AOP（AspectJ CTW）：事务 / 日志 / 权限 |
| tenon-data-mybatis | `org.tenonframework.data.mybatis` | MyBatis 整合：HikariCP 数据源、SqlSessionFactory、Mapper Bean、事务管理 |
| tenon-web | `org.tenonframework.web` | Web 服务（JAX-RS2 + Netty4），支持 Request / Response / Context 参数绑定 |
| tenon-test | `org.tenonframework.test` | JUnit5 / TestNG 整合与 Mock |
| tenon-app | `org.tenonframework.app` | 启动模块：通过 `App.start(Class)` 从 `config.yml` 启动服务 |

示例模块（位于 `examples/` 下）：
| 模块 | 职责 |
|---|---|
| example-mvc | MVC 示例（Main + Controller + Service），由 `tenon-app` 引导启动 |
| example-data-mybatis | MyBatis + H2 示例（Mapper 注入与 `@Transactional` 回滚） |

依赖方向：`core ← log-logback`、`core ← ioc ← context ← aop / web`，`test` 依赖 context，`app` 依赖 web（及 log-logback / ioc / context / core）。

## 注解体系（最终约定）

Tenon 自定义注解：
- `@Component`（构件标记，org.tenonframework.ioc.mark）
- `@Config`、`@Init`、`@Destroy`（ioc.mark）
- `@TenonTest`（test.mark）

沿用 Spring 名字但由 Tenon 自定义（切断 Spring jar 依赖）：
- `@Bean`、`@Value`、`@RequestScope`（ioc.mark）
- `@Transactional`、`@Order`、`@Loggable`、`@RequiresRole`、`@Wirable`（aop.mark）
- `@Controller`（web.mark）

保留的 JSR 标准注解：`@Inject`（JSR-330）、`@Path/@GET/@POST/@PathParam/@QueryParam`（JAX-RS 2.1）、Guice 原生 `@Singleton`。

作用域与构件标记正交：`@Component` 只负责标记构件，`@Singleton` / `@RequestScope` 决定生命周期。

## 关键设计决策（均已采用推荐项）

1. AOP 织入：CTW（编译期织入），构建时由 `aspectj-maven-plugin` 调用 `ajc` 完成，运行时无需 `-javaagent`。
2. 事务边界：自建 `TransactionManager` SPI（`AbstractTransactionManager` 模板），对接数据源时实现 `doBegin/doCommit/doRollback`。
3. Web 拿上下文：静态 `AppContextHolder` 桥接，切面与 Handler 通过它取 AppContext。
4. `@RequestScope`：扫描器识别并注册自定义 Guice Scope，请求进出由 `RequestScopeContext.begin()/end()` 管理。
5. 单例加载：默认 lazy（`Scopes.SINGLETON`），热点 Bean 可改 `asEagerSingleton()`。
6. MVC：纯 JSON API + 轻量视图（`ModelAndView`）。
7. JAX-RS：常用注解子集（Path/Verb/Param/Consumes/Produces）。

## 编译

使用 JDK 17 构建（`--release 17`）与 Maven 3.8+。推荐在 Java 25 LTS 上运行；关闭虚拟线程时，
Java 17 / 21 也可运行。

```bash
export JAVA_HOME=/Users/thc/dev/jdk17/Contents/Home
mvn clean install -DskipTests

# 以 Java 25 LTS 运行（产物仍是 Java 17 字节码）
export JAVA_HOME=/Users/thc/dev/jdk25/Contents/Home
```

模块按依赖顺序自动构建。

## 运行时与虚拟线程

业务逻辑运行在隔离的执行器中。默认使用固定平台线程池，大小为 `app.biz-threads`。当
`app.virtual-threads` 为 `true`（要求 Java 21+ 运行时）时，业务任务改用虚拟线程，而
`app.biz-threads` 变成 `Semaphore` 并发许可数，避免数据库连接和下游调用被打爆。Netty 的
EventLoop 仍使用平台线程，因为 Netty I/O 本身已经是非阻塞的。

请求上下文和 RequestScope 仍使用 `ThreadLocal`，并在每个请求的 `finally` 块中清理；后续
可在不改变部署模型的前提下迁移到 Scoped Values。

## 快速开始

在 `src/main/resources/config.yml` 中配置：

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

定义构件与控制器，然后用一个 Main 类启动：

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

`App.start(Main.class, args)` 会读取 `config.yml`、扫描 `Main` 所在包下的构件、刷新 AppContext 并启动内嵌 Netty 服务。保留原来的 `App.start(Main.class)` 重载，供不需要命令行参数的应用使用。完整可运行示例见 `examples/example-mvc`（运行 `com.example.mvc.Main`）。

### 配置占位符

`config.yml` 中所有字符串值都支持 `${key}` 与 `${key:defaultValue}`。解析顺序为：main 方法参数、JVM 系统属性、环境变量（先精确匹配，再将 `db.host` 归一化匹配为 `DB_HOST`）、同一文件中其他标量配置值。默认值可以为空（`${key:}`），也可以嵌套其他占位符。没有默认值且无法解析的占位符会原样保留。

```yaml
app:
  name: ${APP_NAME:example-mvc}
  port: ${APP_PORT:8080}
datasource:
  db1:
    password: ${DB1_PASSWORD:}
```

`app`、`web`、`logging` 与顶层 `datasource` 段都会应用同样的解析，因此文件路径、数据源 URL、账号密码和 Mapper 包都可以外部化配置。

没有写占位符的标量值也支持同名外部值隐式覆盖。例如配置 `app.port: 8080` 时，设置环境变量 `APP_PORT=9090` 后实际端口为 `9090`。配置路径中的点号和中横线会归一化为下划线（`web.multipart.max-file-size` 对应 `WEB_MULTIPART_MAX_FILE_SIZE`）。main 方法参数优先于系统属性与环境变量，覆盖值会尽量转换回原标量类型。只有 `config.yml` 中已经存在的 key 会被覆盖。

main 方法参数支持 `--key=value`、`--key value`、`-Dkey=value`、`-Dkey value` 与 `key=value` 形式；只有 key 没有 value 时按 `true` 处理。

```bash
java -jar app.jar --app.port=9090 --app.name demo --datasource.db1.password secret
```

## 日志

`tenon-app` 在容器启动前应用可选的 `logging` 配置：`logger.root.level` 设置根日志级别，其余 `logger` 项设置指定包的级别，`appender.console` 与 `appender.file` 控制启用的输出目标及其阈值。文件输出用 `name` + `extension` 作为当前文件，按 `maxFileSize` 滚动并保留 `maxHistory` 个文件，`${app.name}` 会从 `app` 段解析。未配置 `logging` 时仅启用 INFO 级别的控制台输出；未配置 `file` 段时不生成日志文件。

业务代码通过后端无关的日志门面获取日志对象：

```java
private static final Log LOG = LogFactory.getLog(MyService.class);
```

门面由 `tenon-core` 提供，运行时经 `tenon-log-logback` 委托给 Logback。

## Web 上下文

Controller 方法可声明 `Context`、`Request`、`Response` 参数，框架按类型自动绑定当前请求；在请求线程的任意位置调用 `Context.current()` 得到的也是当前上下文。`Context` 通过 `request()` 与 `response()` 暴露当前的请求与响应：

```java
@GET
@Path("/{id}")
public User get(@PathParam("id") long id, Context ctx, Request request, Response response) {
    Context ctx2 = Context.current(); // ctx == ctx2
    response.header("X-Request-Id", request.pathParam("id"));
    return userService.find(id);
}
```

`Request` 提供方法、路径、查询参数、请求头、路径参数、原始 body 与请求级属性，并补充 HTTP 元信息：`uri()`（含查询串的完整 URI）、`protocol()`（如 `HTTP/1.1`）、`contentType()`、`remoteAddress()`、`realIp()`、`cookies()`、`stream()`（返回可重复读取的原始请求体字节流 `InputStream`）及 `isGet()` / `isPost()` 辅助方法；`realIp()` 从代理头（`X-Forwarded-For`、`X-Real-IP` 等）解析客户端真实 IP，缺省回退到 socket 地址；`Response.status(int)`、`Response.header(...)`、`Response.body(...)` 用于设置响应，显式设置的 body 会覆盖方法返回值。

## 文件上传

`multipart/form-data` 上传由 Netty 的 post request decoder 解析。解析是延迟的：只有调用表单字段或文件访问器时才执行，因此不使用上传的请求不会创建临时文件；multipart 请求也不会构造解码后的 body 字符串。临时文件在请求结束后删除，404 与被拒绝的请求同样会清理。

上传配置位于 `web.multipart` 节点：

```yaml
web:
  multipart:
    enabled: true                # 开启上传，默认 true
    max-file-size: 1MB           # 单个文件最大大小，默认 1MB
    max-request-size: 10MB       # 单次请求文件总大小，默认 10MB
    file-size-threshold: 0       # 超过阈值落盘，默认 0，即所有文件都落盘
    location: /tmp/tenon-upload  # 临时目录
```

`max-request-size` 同时作用于 Netty 请求聚合器。单个文件超过 `max-file-size` 或文件总和超过 `max-request-size` 时返回 HTTP 413；`enabled` 为 `false` 时收到 multipart 请求返回 HTTP 400。

Controller 可通过 `@UploadFile` 参数绑定或 `Request` 访问器获取文件：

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

`Request` 另提供 `isMultipart()`、`formFields()`、`formField(name)`、`files()`、`files(name)` 与 `file(name)`。`UploadedFile` 提供 `name()`、`originalName()`、`contentType()`、`size()`、`bytes()`、`inputStream()`、`transferTo(File)` 与 `delete()`。大文件建议使用 `inputStream()` 或 `transferTo(File)`；`bytes()` 会把整个文件读入内存。用 `@UploadFile` 标注的 `List<UploadedFile>` 参数会接收该字段下的全部文件。

## 拦截器

拦截器在请求线程上环绕 Controller 调用。实现 `Interceptor` 并标注 `@Component`，Tenon 会按类型发现构件并按 `order()` 升序执行：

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
            return false; // 短路，跳过 Controller
        }
        return true;
    }
    public int order() { return 20; }
}
```

钩子说明：`matches` 按请求过滤，`beforeHandle` 正序执行（返回 `false` 短路），`afterHandle` 在成功调用后倒序执行，`finalProcess` 在 finally 中始终倒序执行并接收异常或 `null`。所有钩子都以 `Context` 为参数，请求与响应分别通过 `context.request()` 与 `context.response()` 获取。

## MyBatis 整合

`tenon-data-mybatis` 是可选模块。把它加入 classpath 并在 `config.yml` 顶层配置命名数据源后，整合会通过
`TenonModuleProvider` SPI 自动发现，`tenon-app` 无需在编译期依赖数据模块。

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

每个数据源拥有独立的 HikariCP 连接池和 `SqlSessionFactory`，可以指向完全不同的表结构，甚至不同的数据库产品。`main: true` 用于指定主数据源；未指定时，第一个可用数据源为主库。每个数据源的 `mapper-packages` 决定哪些 Mapper Bean 绑定到它：Mapper 绑定到声明其所在包的数据源。上例中 `UserMapper`（`com.example.data.mapper`）路由到 db1 的 H2 `users` 表，`OrderMapper`（`com.example.data.mapper2`）路由到 db2 的 H2 `orders` 表，`ProductMapper`（`com.example.data.mapper3`）路由到 db3 的 MySQL `products` 表。同一个 Mapper 包被多个数据源声明时，优先绑定到主库，否则先声明者优先。

需要在应用模块引入对应的 JDBC 驱动（框架核心不绑定任何驱动）。示例的 db1/db2 使用 H2，db3 使用 `com.mysql:mysql-connector-j`。

模块提供：

- 每个可用数据源各一个 HikariCP `DataSource` 和 MyBatis `SqlSessionFactory`。
- `DataSourceRegistry` 与 `SqlSessionFactoryRegistry` Bean，支持按数据源名称访问。
- 主数据源的 `DataSource` 和 `SqlSessionFactory` Guice 绑定，兼容单数据源写法。
- Mapper 接口注册为 Guice Bean；调用时复用对应数据源的事务 Session，否则使用短生命周期的自动提交 Session。
- 绑定到 tenon-aop SPI 的 `TransactionManager`，使 `@Transactional` 在所有可用数据源上驱动 MyBatis 事务（提交 / 回滚 / 隔离级别 / 只读）；`REQUIRES_NEW` 会挂起并恢复外层 Session。各数据源独立提交，不属于 XA 分布式事务。

可以直接注入 Mapper，或在 Service 上使用声明式事务：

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

`example-data-mybatis` 模块提供可运行的三数据源示例。db1 在 H2 存放 `users`（`/data/users`），db2 在 H2 存放 `orders`（`/data/orders`），db3 在 MySQL 存放 `products`（`/data/products`），三者结构各不相同。注入各 Mapper 即自动路由到其所属数据源，因此 `ProductService` 只需 `@Inject ProductMapper` 加 `@Transactional`，无需手动选择 Session。示例还提供注册表端点（`GET /data/users/sources`）以及三个数据源各自的强制回滚端点。

## 自定义注解 AOP

AOP 采用 AspectJ 编译期织入（CTW）。切面在构建时由 `ajc` 织入业务 class，应用用普通 JVM 启动即可，无需 `-javaagent`：

```bash
java -cp ... com.example.mvc.Main
```

在自己的模块中启用织入时，应用 `aspectj-maven-plugin` 并把 `tenon-aop` 声明为 aspect library（见 `examples/example-mvc/pom.xml`）。只有该模块中经 `ajc` 编译的类会被织入，classpath 上的依赖不会重新织入。

`tenon-aop` 提供通用 `AnnotationDrivenAspect`。只要为某个运行时注解注册 `AnnotationAdvice`，该注解即可作为切点。把 advice 标记为 `@Component` 由容器发现，也可通过 `META-INF/services/org.tenonframework.aop.advice.AnnotationAdvice` 暴露：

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
        return point.proceed(); // 继续执行后续 advice 与目标方法
    }
    public int order() { return 20; }
}
```

注解可标注在方法或类上。多个 advice 按 `order()` 升序执行，每个 advice 必须调用 `proceed()` 才会继续。内置 `@Transactional`、`@RequiresRole`、`@Loggable` 仍使用各自的固定切点，同样在构建期织入。`example-mvc` 中提供了可运行的 `@Audit` 示例。

## 已知骨架待扩展项

以下是为保证骨架可编译而留的简化点，生产化时需补全：
1. `@Bean` 方法级构件绑定（Provider 方法）尚未在 TenonModule 中实现。
2. `TenonBeanConfigurerAspect` 的 `percflow` 构造拦截建议改为 `src/main/aspect` 下的 `.aj` 文件用 ajc 编译。
3. `ClassPathScanner` 仅扫描文件目录，未扫描 jar 内的 class。
4. `AbstractTransactionManager` 的 `REQUIRES_NEW` 挂起逻辑为简化版，未保存挂起资源。
5. `@Value` 字段注入的 Environment 联动尚未在生命周期监听中实现。
