# 配置体系

Tenon 从 classpath 根加载 `config.yml`，并可选加载环境专属的 profile 文件。`ConfigLoader` 把合并后的结果解析为 `AppConfig`（应用设置）、属性 Map（供 `Environment` / `@Value` / 条件注解使用）和 `LoggingConfig`；各扩展模块从同一份合并配置中读取对应子节。

## 配置文件与环境 profile

`ConfigResources` 在加载器读取之前先确定实际生效的 YAML 配置源：

1. **基础文件**：classpath 下的 `config.yml`，或由 `config.path` 指定的外部文件。
2. **Profile 文件**：当 `app.env = dev` 时，加载基础文件同目录下的 `config-dev.yml`（基础文件来自 classpath 时则从 classpath 加载）。Profile 配置深度合并覆盖基础配置：嵌套 Map 递归合并，标量与列表由 Profile 替换。
3. **严格校验**：声明了 `app.env` 但找不到对应 profile 文件时，启动直接抛 `IllegalStateException` 并指明缺失文件；显式通过 `config.path` 指定的外部文件不存在时同样启动报错。未指定 `config.path` 且 classpath 下没有 `config.yml` 时仍保持原有默认配置行为。

```yaml
# config.yml
app:
  name: my-app
  port: 8080
  env: dev
```
```yaml
# config-dev.yml
app:
  port: 9090
web:
  cors:
    enabled: true
```

`app.env` 也可由外部参数覆盖（`--app.env=prod`、`-Dapp.env=prod`、`APP_ENV=prod`），从而加载 `config-prod.yml`。若基础文件本身已是对应 profile 文件（例如 `-Dconfig.path=/opt/config-dev.yml` 且 `app.env=dev`），不会重复追加 profile 后缀。

### 指定外部配置文件

支持以下形式：

```bash
java -Dconfig.path=/opt/tenon/config.yml -jar app.jar
java -jar app.jar --config.path=/opt/tenon/config.yml
java -jar app.jar --config.path /opt/tenon/config.yml
java -jar app.jar -Dconfig.path=/opt/tenon/config.yml
CONFIG_PATH=/opt/tenon/config.yml java -jar app.jar
java -jar app.jar --config.path=classpath:config.yml
```

例如 `-Dconfig.path=/opt/tenon/config.yml` 且 `app.env=dev` 时，会继续加载 `/opt/tenon/config-dev.yml`。不带目录的相对文件名也会回退到 classpath 查找。

## 完整配置示例

```yaml
app:
  name: example-mvc
  port: 8080
  env: dev

server:
  undertow:
    io-threads: 11
    worker-threads: 200
    buffer-size: 16KB
  tomcat:
    max-threads: 200
    min-spare-threads: 4
    connection-timeout: 20000
    keep-alive-timeout: 30000
    processor-cache: 500

web:
  multipart:
    enabled: true
    max-file-size: 1MB
    max-request-size: 10MB
    file-size-threshold: 0
    location: /tmp/tenon-upload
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
  validator:
    enabled: true
    fail-fast: false
    groups: []
  static:
    enabled: true
    path-pattern: /**
    cache-seconds: 3600
    locations:
      - classpath:/static/**
      - file:./dist/**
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
        /admin/**: authc, roles[admin]
        /**: authc

logging:
  logger:
    "root": { level: INFO }
    "com.example": { level: DEBUG }
  appender:
    console:
      enable: true
      level: INFO
    file:
      enable: true
      name: "logs/${app.name}"
      level: INFO
      extension: ".log"
      maxFileSize: "10MB"
      maxHistory: "7"

datasource:
  db1:
    main: true
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db1"
    username: sa
    password: ""
    mybatis:
      mapper-packages: [com.example.data.mapper]
      mapper-locations: [classpath:mapper/db1/*.xml]
```

各子节的字段含义见 [配置项速查](/zh/reference/config) 与对应功能章节。

## 配置节一览

| 节点 | 消费方 | 说明 |
| --- | --- | --- |
| `app` | `ConfigLoader` → `AppConfig` | 应用名、端口、环境 |
| `server.undertow` / `server.tomcat` | `ConfigLoader` → `ServerConfig` | 容器专属线程、缓冲区与超时设置 |
| `web.multipart` | `MultipartConfig` | 上传开关、大小限制、落盘阈值与目录 |
| `web.serialization` | `SerializationConfig` | Jackson 序列化行为 |
| `web.cors` | `tenon-web-cors` | 跨域白名单与路径 |
| `web.i18n` | `tenon-web-i18n` | 语言、消息资源、内联消息 |
| `web.validator` | `tenon-web-validator` | 校验开关、fail-fast、分组 |
| `web.static` | `tenon-web-static` | 静态资源路径与位置 |
| `web.security.shiro` / `web.shiro` | `tenon-web-security-shiro` | 用户、角色、过滤链 |
| `logging` | `tenon-log-logback` | 日志级别与 appender |
| `datasource`（顶层） | `tenon-data-mybatis` | 多数据源及各自的 MyBatis 设置 |

::: tip 键名风格
框架内部同时接受 **kebab-case** 与 **camelCase**（如 `date-format` 与 `dateFormat`、`max-age` 与 `maxAge`）。YAML 里推荐统一用 kebab-case。
:::

## 占位符

字符串值支持 `${key}` 与 `${key:defaultValue}`，并支持**嵌套占位符**：

```yaml
app:
  name: demo
  env: ${DEPLOY_ENV:dev}
web:
  static:
    locations:
      - file:./${app.name}/dist/**
logging:
  appender:
    file:
      name: "logs/${app.name}-${app.env:${DEPLOY_ENV:local}}"
```

解析要点：

- 支持多级嵌套，逐层展开；默认值里还能再放占位符。
- 未定义且无默认值时保留原文本，不会抛异常。
- 占位符解析发生在外部覆盖之前，因此被环境变量覆盖的叶子值优先。
- `Environment.resolvePlaceholders(text)` 可在业务代码里复用同一套解析。

## 覆盖优先级

从高到低：

```text
@TenonTest(properties = ...)   （仅测试上下文）
        ↓
main 方法参数（--key=value / -Dkey=value / key=value …）
        ↓
JVM 系统属性（-Dkey=value）
        ↓
环境变量（APP_PORT、APP_ENV …）
        ↓
config.yml + config-<app.env>.yml 合并后的文件值
```

**只有合并后的配置文件中已存在的键才会被隐式覆盖**——不能凭空用环境变量注入一个文件里没有的配置叶子。

### 环境变量命名

把点式配置路径的点与横线换成下划线并大写：`app.port` → `APP_PORT`，`web.multipart.max-file-size` → `WEB_MULTIPART_MAX_FILE_SIZE`。同名环境变量会隐式覆盖对应标量叶子。

```bash
APP_PORT=9090 WEB_CORS_ENABLED=false java -jar app.jar
```

### main 参数形式

```bash
java -jar app.jar --app.port=9090
java -jar app.jar --app.port 9090
java -jar app.jar -Dapp.port=9090
java -jar app.jar -Dapp.port 9090
java -jar app.jar app.port=9090
```

### 测试属性

```java
@TenonTest(properties = {"app.port=19090", "web.cors.enabled=false"})
class PortOverrideTest { /* ... */ }
```

测试结束后属性会还原，不污染其他测试上下文。详见 [测试](/zh/guide/testing)。

## 在代码中读取配置

```java
@Inject private Environment env;   // 或 appContext.getEnvironment()

String name = env.getProperty("app.name");
String port = env.getProperty("app.port", "8080");
String text = env.resolvePlaceholders("${app.name}-${app.env:dev}");
```

字段注入用 `@Value("${key}")`：

```java
@Component
public class GreetingService {
    @Value("${app.name}")
    private String appName;

    @Value("${app.port:8080}")
    private int port;
}
```

`@Value` 也用于 `@Bean` 方法参数；其余参数由 Guice 注入。

## 常见误区

| 误区 | 正确做法 |
| --- | --- |
| 认为环境变量能新增配置键 | 先在 `config.yml` 声明该叶子，才能被隐式覆盖 |
| 在 `app` 下写 `web` 子节 | `web` 与 `datasource` 都是**顶层**节点 |
| 用 `javax.*` 或旧版配置键 | 全套使用 `jakarta.*`；键名以本章为准 |
| 把大小写成 `1048576` 之外的裸数字 | 大小支持 `1MB` / `10 MB` 这类可读单位（`SizeUtils`） |

## 下一步

- [IOC 与依赖注入](/zh/guide/ioc)：条件注解如何读取这里的属性
- [配置项速查](/zh/reference/config)：所有键的默认值表
