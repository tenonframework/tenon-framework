# Tenon Framework

## 基本介绍

一个基于 Guice 与 Netty 4 的轻量级 Java 应用框架，提供 JAX-RS 风格路由、IOC 容器、基于 Guice 的 AOP、多数据源 MyBatis 整合和内嵌 HTTP 服务，不依赖 Spring。

- Java 17 编译基线，Java 25 运行，可选虚拟线程
- 通过单一 `config.yml` 启动应用
- 配置优先级：测试属性、命令行参数、JVM 系统属性、环境变量、配置文件原值

## 模块介绍

### 框架模块

| 模块 | 包 | 职责 |
|---|---|---|
| tenon-core | `org.tenonframework.core` | 资源访问、类型转换、日志适配、工具类、作用域值/线程本地值 |
| tenon-log-logback | `org.tenonframework.log` | Logback 后端：YAML 驱动的日志级别与滚动文件 |
| tenon-ioc | `org.tenonframework.ioc` | Guice IOC：构件扫描、作用域、生命周期 |
| tenon-context | `org.tenonframework.context` | AppContext、事件、环境、i18n |
| tenon-aop | `org.tenonframework.aop` | Guice AOP：事务、日志、权限、自定义 advice |
| tenon-data-mybatis | `org.tenonframework.data.mybatis` | HikariCP 数据源、SqlSessionFactory、Mapper Bean、事务 |
| tenon-web | `org.tenonframework.web` | JAX-RS 风格 MVC on Netty 4，Request / Response / Context 绑定 |
| tenon-web-cors | `org.tenonframework.web.cors` | 通过路由前 RequestFilter 实现 CORS 预检与响应头注入 |
| tenon-web-i18n | `org.tenonframework.web.i18n` | YAML 配置的消息资源与按请求解析语言 |
| tenon-web-validator | `org.tenonframework.web.validator` | 基于 JSR-303 的 Controller 参数校验与国际化消息 |
| tenon-web-static | `org.tenonframework.web.staticres` | 从 classpath 与本地目录映射静态资源 |
| tenon-web-security-shiro | `org.tenonframework.web.shiro` | 整合 Apache Shiro 3：认证、授权与 YAML 过滤链 |
| tenon-test | `org.tenonframework.test` | JUnit 5 / TestNG 整合、Stub、HTTP 测试服务 |
| tenon-app | `org.tenonframework.app` | 启动模块：从 `config.yml` 启动服务 |

### 示例模块

| 模块 | 职责 |
|---|---|
| example-mvc | MVC 示例：Controller、Service 与拦截器 |
| example-data-mybatis | MyBatis 示例：db1/db2 使用 H2，db3 使用 MySQL |
| example-test-case | 两个示例应用的集中回归测试模块 |

依赖方向：`core <- log-logback`、`core <- ioc <- context <- aop / web`；`web-cors`、`web-i18n`、`web-static` 依赖 `web`；`web-validator` 依赖 `web` 与 `web-i18n`；`app` 依赖 `web` 及其他框架模块；`test` 依赖 `context`、`web`、`app`；`example-test-case` 同时依赖两个示例模块。可选集成模块（AOP、MyBatis、CORS、I18n、Validator、Static、Shiro）均通过 `TenonModuleProvider` SPI 自注册。

## 开发

### 应用入口

```java
public class Main {
    public static void main(String[] args) {
        App.start(Main.class, args);
    }
}
```

`App.start` 会扫描 `Main` 所在包、构建 Guice 上下文并启动内嵌服务。不需要命令行参数时可使用 `App.start(Main.class)` 重载。

### 构件与路由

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

`Context` 通过 `request()` 与 `response()` 暴露当前请求和响应。拦截器实现 `beforeHandle`、`afterHandle`、`finalProcess`，按 `order()` 排序执行。

主要注解：`@Component`、`@Config`、`@Bean`、`@ConditionalOnProperty`、`@ConditionalOnBean`、`@ConditionalOnMissingBean`、`@ConditionalOnExpression`、`@Value`、`@Init`、`@Destroy`（ioc.mark）；`@Controller`（web.mark）；`@Transactional`、`@RequiresRole`、`@Loggable`、`@Order`（aop.mark）；Jakarta RESTful Web Services 4.0 路由与参数注解；JSR-330 `@Inject`。

### 路径匹配规则

`RequestFilter` 与 `Interceptor` 可通过 `pathMatcher()` 声明生效路径。默认返回 `null`（对所有路径生效）；非 null 时默认 `matches()` 直接委托给 `PathMatcher.match(requestPath)`。建议构建一次并存为成员变量，避免每个请求重复创建：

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

`include` 与 `exclude` 均支持数组/可变参数与集合。模式采用 Ant 语法：`**` 匹配零个或多个路径段，`*` 与 `?` 在单个段内匹配。exclude 优先于 include；未配置 include 时匹配所有路径。`PathMatcher.antMatch(pattern, path)` 是 CORS 与静态资源模块共用的统一实现。

### 应用上下文分层

`App.start()` 返回只读的 `AppContext`：提供 Bean 查找、环境、事件发布与消息解析，不含任何生命周期方法。生命周期操作归属 `ConfigurableAppContext`，由引导层与 `TenonServer` 内部持有：

| 接口 | 用途 |
| --- | --- |
| `AppContext` | 暴露给应用代码的只读服务 |
| `ConfigurableAppContext` | 引导期执行一次 `refresh()`、优雅关闭最后一步 `close()`；继承 `AutoCloseable` |

`BeanFactory` 同样为只读接口，因此持有任一接口的代码都无法直接销毁容器。请勿直接调用 `close()`，应使用 `TenonServer.stop()`（或 JVM shutdown hook），它会先排在途请求并停止 Netty event loop。

### 作用域值

`org.tenonframework.core.thread.ThreadValue` 是框架统一的请求级状态容器。Java 25 及以上通过反射创建 JDK `ScopedValue`（编译基线为 `--release 17`），Java 17–24 降级为 `ThreadLocal`；`ThreadValue.backend()` 返回当前后端。

Scoped Value 在其作用域内不可变，而框架代码需要 `set` / `remove`，因此每个作用域绑定一个可变 slot。`HttpHandler` 会为每个业务任务建立结构化作用域，`WebContextHolder`、`RequestScopeContext`、`PlaceholderResolver`、`AbstractTransactionManager`、`SecurityContext` 与 `SqlSessionContext` 全部改用 `ThreadValue`：请求结束即自动解绑，不会在线程池或虚拟线程复用时泄漏。

```java
private static final ThreadValue<Context> CURRENT = ThreadValue.newInstance();

ThreadValue.scope().with(CURRENT, context).run(() -> {
    CURRENT.get();                    // "context"
});                                   // 绑定自动消失

CURRENT.runWhere(other, task);         // 单容器作用域
CURRENT.callWhere(other, callable);    // 带返回值的作用域
```

`newInstance()` 初始为空；`withInitial(Supplier)` 在首次 `get()` 时惰性初始化。两种后端下 `get` / `set` / `remove` / `isBound` 均保持类 ThreadLocal 语义；Java 25 在结构化作用域之外同样使用 ThreadLocal slot，因此引导层与测试代码可使用同一套 API。Apache Shiro 自行管理 `ThreadContext`，不受影响。

### 生命周期回调

`@Init` 在 Bean 实例化后执行，`@Destroy` 在容器关闭时执行。两者对扫描注册的组件和 `@Bean` 工厂方法返回的对象均生效，回调方法必须无参数。销毁注册表按应用上下文隔离。关闭容器是幂等的；`TenonServer.stop()`（含 JVM shutdown hook）会自动关闭容器，因此生产环境正常退出时 `@Destroy` 会被触发。

### 优雅关闭

`TenonServer.stop()` 按固定顺序关闭：原子拒绝新请求（返回 503）→ 关闭监听通道 → 等待在途业务任务完成 → 再停止 Netty event loop → 最后关闭应用上下文。event loop 保持存活直到业务线程池排空完毕，确保在途处理器仍能写回响应。宽限期届满后才会强制中断任务。`stop()` 是幂等的，从 shutdown hook 或测试中多次调用都安全。

所有关闭超时都在 `app.shutdown` 下配置（单位秒）：`drain-timeout-seconds`（默认 30，`shutdownNow()` 前的 `awaitTermination`）、`force-timeout-seconds`（默认 5，`shutdownNow()` 后的 `awaitTermination`）、`netty-quiet-period-seconds`（默认 0）与 `netty-timeout-seconds`（默认 10）——后两者传给 Netty 的 `shutdownGracefully(quietPeriod, timeout, unit)`。键名同时支持短横线与驼峰两种写法，并可通过同名环境变量、系统属性、命令行参数或 `@TenonTest(properties)` 覆盖。

### 工厂 Bean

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

Tenon 构件上的 `@Bean` 方法会创建单例 Bean；`@Bean("name")` 还会注册一个命名别名。方法参数从 Guice 注入，也可用 `@Value("${key}")` 解析配置值。条件注解可声明在构件类或 `@Bean` 方法上，所有声明的条件都必须满足：

- `@ConditionalOnProperty` 匹配配置值，支持 `havingValue` 与 `matchIfMissing`。
- `@ConditionalOnBean` 与 `@ConditionalOnMissingBean` 按类型或名称检查容器中此前已注册的 Bean 定义。
- `@ConditionalOnExpression` 在上下文创建时用 Aviator 表达式判断，支持嵌套配置值（`app.env`）、归一化别名（`app_env`）和占位符（`'${app.env}' == 'dev'`）。

工厂方法按稳定的字母顺序扫描，因此基于 Bean 的条件判断结果是可预期的。

### 配置

`config.yml` 从 classpath 加载：

```yaml
app:
  name: example-mvc
  port: 8080
  env: dev
  biz-threads: 200
  virtual-threads: false
  shutdown:
    drain-timeout-seconds: 30    # shutdownNow() 前等待在途任务的秒数
    force-timeout-seconds: 5     # shutdownNow() 后等待的秒数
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
      # JSR-303 约束引用的消息 key；{min}/{value} 由 Hibernate Validator 按当前语言插值
      # user.name.notblank、user.age.min 可放在同一语言节点下。
  validator:
    enabled: true
    fail-fast: false
    groups: []            # 可选的校验分组类名
  static:
    enabled: true
    path-pattern: /**     # 作为静态内容提供的 URL 前缀
    cache-seconds: 3600   # 0 表示不输出 Cache-Control 头
    locations:
      - classpath:/static/**   # resources 目录
      - file:./dist/**         # 应用 jar 所在目录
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

字符串值支持 `${key}` 与 `${key:defaultValue}`，包括多层嵌套。标量叶子节点支持同名外部值隐式覆盖，点号和中横线会转成下划线（`app.port` -> `APP_PORT`）。

优先级：测试中的 `@TenonTest(properties = ...)`、main 方法参数、JVM 系统属性、环境变量、同一文件中的值。只有 `config.yml` 中已存在的 key 会被隐式覆盖。

main 方法参数支持 `--key=value`、`--key value`、`-Dkey=value`、`-Dkey value` 与 `key=value`。

JSON 序列化配置位于 `web.serialization`，同时作用于请求体绑定和控制器响应。`dateFormat` 与 `timeZone` 用于格式化 `Date` 和 `LocalDateTime`；`dateAsMillisecond: true` 时两者改为输出毫秒时间戳。`longAsString` 将 `long` 输出为字符串，`boolAsInt` 将布尔值输出为 `1`/`0`，`enumAsName: true` 时枚举输出名称，默认输出序号。默认情况下值为 `null` 的 Bean 字段会被省略；`nullAsWriteable: true` 会输出所有 null 字段，启用任意 `nullStringAsEmpty`、`nullBoolAsFalse`、`nullNumberAsZero`、`nullArrayAsEmpty` 时会替换对应类型的 null 值，并隐式开启所有 null 字段输出。同时支持 `date-format` 这类短横线形式的键名。

### AOP 与数据访问

AOP 使用 Guice 方法拦截，无需字节码织入器或 `-javaagent`。为任意运行时注解注册 `AnnotationAdvice` 组件即可将其作为切点。拦截仅作用于 Guice 管理的 Bean 及 public/protected 非 final 实例方法，类内部自调用不会触发拦截。

数据源在 `config.yml` 顶层 `datasource` 节点下按名称配置，每个数据源拥有独立的 HikariCP 连接池、MyBatis 配置与 Mapper 包。Mapper Bean 按所属 Mapper 包路由，`@Transactional` 使用当前 Mapper 所属的数据源。

SQL 支持两种编写方式：由各数据源 `mapper-locations`（classpath 通配符）指定的 XML Mapper 文件，或直接写在 Mapper 接口上的 `@Select` / `@Insert` / `@Update` / `@Delete` 注解。示例同时覆盖两种方式及混用场景：`UserMapper`（db1）与 `ProductMapper`（db3）使用 XML；`OrderMapper`（db2）在**同一个接口内混用**——`insert`、`findById`、`findAll`、`deleteById` 使用注解，`findByUser` 来自 `mapper/db2/OrderMapper.xml`，因此 db2 也配置了 `mapper-locations`。只要方法不重复定义，两种方式即可共存：框架先注册接口（解析注解），再加载 `mapper-locations` 的 XML，因此 XML 中新增 id 的语句会正常注册。同一个方法不要同时用两种方式定义——注解先注册，同 id 的 XML 语句会被静默忽略、以注解为准（若 XML 先于 Mapper 加载，则会报 `Mapped Statements collection already contains key ...` 并在启动阶段失败）。XML 额外支持 `resultMap`、`<sql>` 片段与 `<include>`；通配符同时支持目录与 jar 内条目展开，因此 fat jar 与 IDE 环境加载相同的 XML 文件。

### CORS

将 `tenon-web-cors` 加入 classpath 即可启用跨域支持，它通过 `TenonModuleProvider` SPI 自注册。CORS 以实现 `RequestFilter` 的方式在**路由匹配之前**运行于 event loop，因此即使没有对应的 Controller 路由，预检 `OPTIONS` 请求也会得到 `204` 响应。配置有两种方式：在 `config.yml` 的 `web.cors` 节点（见上方配置示例），或通过 `@Bean CorsConfiguration` 编程式声明，后者优先。`path-patterns` 使用 Ant 风格匹配（`/**`、`/api/**`、`/api/*`、精确路径），默认 `/**`。启用 `Allow-Credentials` 时会回显具体 Origin 而非 `*`（浏览器会拒绝带凭据的 `*`）；没有 `Origin` 头或来源不被允许的请求不会被改动。

### 国际化

将 `tenon-web-i18n` 加入 classpath 即可启用国际化，它通过 `TenonModuleProvider` SPI 自注册。语言、消息资源与内联消息均在 `config.yml` 的 `web.i18n` 节点配置（见上方配置示例）。资源文件是按语言分组的 YAML 文档，例如 `i18n/messages.yml` 中以 `zh_CN:`、`en_US:` 作为顶层节点；`messages` 内联配置优先于资源文件。字符串值支持与 `config.yml` 相同的占位符和外部覆盖。`@Bean I18nConfiguration` 优先于 YAML 配置。

`I18nFilter` 在路由匹配之前运行，先按 `locale-param`、再按 `locale-header`（可为 `Accept-Language`）解析语言，将结果保存为请求属性并默认写入 `Content-Language`。在 Controller 或 Service 中注入 `MessageSource`，调用 `getMessage(key, arguments)` 即可取词，`{0}` 占位符由 `MessageFormat` 格式化。缺少 key 时返回 key 本身；地区语言缺少消息时回退到语言包，再回退到默认语言。Filter 设置的请求属性现在会在同一请求的多个 Request 视图间共享。

### Bean 校验

将 `tenon-web-validator` 加入 classpath 即可启用 JSR-303（Bean Validation 2.0）支持，它通过 `TenonModuleProvider` SPI 自注册，并传递依赖 `tenon-web-i18n`。在 Controller 方法参数上使用标准约束注解（`@NotBlank`、`@Min`，请求体 DTO 上的 `@Valid` 等）。参数解析完成后、Controller 调用之前，`Jsr303ArgumentValidator` 会调用底层校验器的 `ExecutableValidator`；出现违规时以 HTTP 400 返回稳定结构的响应体：

```json
{
  "error": "validation failed",
  "violations": [
    {"field": "create.form.name", "code": "NotBlank", "message": "用户名不能为空", "rejectedValue": ""}
  ]
}
```

在 `config.yml` 的 `web.validator` 节点配置 `enabled`、`fail-fast` 与校验 `groups`（kebab-case 或 camelCase 均可），也可通过 `@Bean ValidatorConfiguration` 覆盖，后者优先。`fail-fast` 让响应只返回第一个违规。所有已注册 `ArgumentValidator` Bean 的违规项会被合并后一次性返回。

约束消息按当前请求语言解析。形如 `@NotBlank(message = "{user.name.notblank}")` 的消息会在 `web.i18n` 消息包中查找，解析出的模式中的 `{min}` / `{value}` 变量由 Hibernate Validator 继续插值。未配置 Tenon 消息时，标准 key（如 `{jakarta.validation.constraints.NotBlank.message}`）与 `ValidationMessages.properties` 资源包仍然有效。i18n 模块提供的 `MessageSource.getMessagePattern(...)` 返回原始模式，保证变量不被提前格式化。

Web 层持有 `ArgumentValidator` / `ValidationException` / `ValidationError` 契约，因此自定义校验器无需依赖任何具体校验 API 即可作为 Bean 注册。

### 静态资源

将 `tenon-web-static` 加入 classpath 即可提供静态文件服务，它通过 `TenonModuleProvider` SPI 自注册。它作为 `RequestFilter` 在路由匹配之前运行：当 `GET`/`HEAD` 请求落在 `web.static.path-pattern` 下，且命中某个 `locations` 中的文件时，文件会以原始字节写出（自动推断 `Content-Type`，并可输出 `Cache-Control`），请求被短路。若没有命中文件，则继续正常路由，Controller 路由不受影响。

location 分为 `classpath:/...`（classpath 资源）与 `file:...`（文件系统）。末尾的 `/**` 表示递归根目录。对于 `file:` location，`./` 相对于应用 jar 所在目录解析，因此 `file:./dist/**` 提供 `<jar目录>/dist/` 下的文件；也支持绝对路径如 `file:/opt/app/dist/**`。含 `..` 的路径会被拒绝。配置写在 `config.yml` 的 `web.static` 节点（见上方示例），或通过 `@Bean StaticConfiguration` 提供，后者优先。可选的 `cache-seconds` 会输出 `Cache-Control: max-age=<n>`，为 0 时不输出。

### 文件下载

Controller 方法可以直接返回原始字节或流式响应体，而不必返回 JSON。`RawBody` 在内存中持有 `byte[]`；`StreamBody` 通过 Netty 的 `ChunkedWriteHandler` 从 `Path` 或 `InputStream` 流式写出，大文件不会整体进入内存。两者位于 `org.tenonframework.web.adapt`，也可以通过 `Response.body(...)` 设置，显式 body 会覆盖方法返回值。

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

设置文件名后会输出 `Content-Disposition: attachment`，同时给出 ASCII 的 `filename` 兜底值与 RFC 5987 的 `filename*`（UTF-8 百分号编码）参数，因此中文文件名不会乱码；不设置文件名则以内联方式输出字节。`MimeTypes.guess(...)` 根据扩展名推断 `Content-Type`，未识别时为 `application/octet-stream`。通过 `Response.header(...)` 显式设置的 `Content-Type` / `Content-Disposition` 始终优先，`writeJson` 也不再覆盖调用方指定的 `Content-Type`。

`Path` 响应体长度已知，使用 `Content-Length`；`InputStream` 响应体采用分块传输编码。`HEAD` 请求只返回响应头（含 `Content-Length` 与 `Content-Disposition`），且在没有 `HEAD` 路由时回落到对应的 `GET` 路由。暂未实现 Range 请求、`ETag` 与 `Last-Modified`。

### Apache Shiro 安全

将 `tenon-web-security-shiro` 加入 classpath 即可整合 Apache Shiro 3.0.2，它通过 `TenonModuleProvider` SPI 自注册。配置写在 `config.yml` 的 `web.security.shiro` 节点（也支持更短的 `web.shiro` 别名），或提供 `@Bean ShiroConfiguration`，后者优先。未配置 `filter-chains` 时拦截器是空操作，仅添加依赖不会改变现有路由行为。

由于 Tenon 的 RequestFilter 运行在 Netty event loop，而 Controller 运行在独立业务线程池，本整合采用 `Interceptor` 而非 `RequestFilter`：Shiro 基于 ThreadLocal 的 `Subject` 在 Controller 线程上创建并绑定，因此应用代码可直接调用 `SecurityUtils.getSubject()`；请求结束后清理全部 `ThreadContext` 状态，避免线程池中的 Subject 泄漏到下一个请求。Shiro 原生会话通过 `session-cookie-name` 指定的 Cookie 与 HTTP 桥接：登录时输出 `Set-Cookie`，后续请求据此 sessionId 重建 Subject。

```java
@POST @Path("/login")
public Map<String, Object> login(LoginForm form) {
    SecurityUtils.getSubject().login(new UsernamePasswordToken(form.username, form.password));
    return Collections.singletonMap("status", "ok");
}
```

`users` 声明明文账号，可带 `roles` 与直接的 `permissions`；`roles` 将角色映射到权限串，支持 `user:*` 这类 Shiro 通配语法。`filter-chains` 是有序、首个匹配生效的 Ant 路径映射，值为逗号分隔的规则：`anon`、`authc`、`user`、`guest`、`logout`、`roles[a,b]`、`perms[a,b]`。拒绝时返回 `401` / `403` 的 JSON 错误，配置 `login-url` / `unauthorized-url` 时改为重定向。`logout` 会停止会话并使 Cookie 过期。

YAML Realm 使用 Shiro 的 `SimpleCredentialsMatcher` 比较明文密码。生产环境建议提供 `@Bean Realm`、`@Bean CredentialsMatcher` 或完整的 `@Bean SecurityManager`，优先级依次升高。原生会话默认使用内存 `MemorySessionDAO`；集群部署需通过自定义 `SecurityManager` 接入分布式 `SessionDAO`。作为拦截器，过滤链只作用于匹配到的 Controller 路由，不覆盖由 `RequestFilter` 短路提供的静态资源。

## 测试

所有示例测试集中在 `examples/example-test-case`。

- **Service 测试**：使用 `@TenonTest` 与 JUnit 5 的 `TenonExtension`，依赖由 Guice 注入，`@Stub` 字段由 Mockito mock 替换。
- **作用域值**：`ThreadValueTest` 覆盖两种后端、`withInitial`、嵌套 `runWhere`、`callWhere` 异常、作用域隔离、线程隔离与线程池复用不泄漏；该套件在 JDK 17 的 ThreadLocal 后端下同样通过。
- **HTTP 测试**：`TenonHttpServer` 在随机端口启动真实 Netty 服务，并提供简化的请求辅助方法。
- **配置覆盖**：`@TenonTest(properties = {"app.port=19090"})` 在该测试上下文中覆盖 `config.yml`，结束后自动恢复。
- **工厂 Bean**：`BeanFactoryTest` 覆盖 `@Bean` 创建、命名别名、`@Value` 参数以及四个条件注解的类级别与创建/跳过路径。
- **序列化**：`SerializationConfigTest` 覆盖日期、数字、布尔、枚举与 null 开关；`SerializationHttpTest` 验证 `web.serialization` 覆盖项会作用于真实 HTTP 响应。
- **国际化**：`I18nConfigFileTest` 覆盖 YAML 配置、内联与外部消息、语言参数、`Accept-Language` 与回退；`I18nBeanConfigTest` 验证 `@Bean I18nConfiguration` 优先与 SPI Filter 注册。
- **Bean 校验**：`ValidatorConfigFileTest` 覆盖 `web.validator` 配置、HTTP 400 响应、全部违规项与两种语言的本地化消息；`ValidatorBeanConfigTest` 验证 `@Bean ValidatorConfiguration` 优先与 fail-fast 行为。
- **静态资源**：`StaticConfigFileTest` 覆盖 classpath location、内容类型、缓存头、嵌套文件、回退到 Controller 路由、HEAD 请求与目录穿越防护；`StaticBeanConfigTest` 验证 `@Bean StaticConfiguration` 优先与 `file:` location。
- **文件下载**：`DownloadHttpTest` 覆盖原始字节、流式文件、分块编码、中文文件名、显式 body、自定义 Content-Type 与 HEAD 响应头；`DownloadBodyTest` 校验 MIME 推断、响应头编码与响应体元数据。
- **Shiro 安全**：`ShiroConfigTest` 覆盖 YAML 加载、过滤链规则解析、权限解析与 `@Bean` 优先；`ShiroHttpTest` 通过真实 HTTP 验证登录会话、Cookie 桥接、`authc` / `roles` / `perms` / `logout` 链与 Subject 可见性；`ShiroBeanConfigTest` 验证运行中服务的 `@Bean ShiroConfiguration` 优先。
- **XML Mapper**：`XmlMapperTest` 校验 `mapper-locations` 的语句按数据源注册（含 db2 的 `findByUser`）、彼此隔离且可实际执行。
- **注解 Mapper**：`AnnotationMapperTest` 覆盖 `OrderMapper` 的四个注解语句注册与执行，并用「注解写入 → XML 查询」验证同一接口内两种方式共存。

该模块使用共享的 `src/test/resources/config.yml` 合并两个示例应用的配置。`ClassPathScanner` 同时支持目录与 jar 资源，因此测试在 Reactor 构建和已安装 jar 两种方式下都能运行。

```bash
mvn test
mvn -pl examples/example-test-case test
```

`TenonServer` 还提供 `startAsync()`、`boundPort()` 与 `stop()`，供测试自行管理服务生命周期。

## 构建

使用 JDK 17（`--release 17`）与 Maven 3.8+ 构建。推荐 Java 25 运行；关闭虚拟线程时 Java 17 和 21 也可运行。虚拟线程需要 Java 21+，通过 `app.virtual-threads: true` 启用。

```bash
export JAVA_HOME=/path/to/jdk17
mvn clean install
```

模块按依赖顺序自动构建。`mvn package` 会通过 Maven Shade Plugin 为可运行示例额外生成一个自包含的 fat jar（`*-all.jar`），主构件仍为瘦 jar，避免影响依赖它的模块。

```bash
java -jar examples/example-mvc/target/example-mvc-1.0.0-SNAPSHOT-all.jar
java -jar examples/example-data-mybatis/target/example-data-mybatis-1.0.0-SNAPSHOT-all.jar
```

内嵌服务监听 `config.yml` 中配置的端口。Shade 会合并 `META-INF/services` 描述文件，因此 fat jar 中 Guice AOP 与 MyBatis 的模块提供者仍然生效。
