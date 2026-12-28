# Configuration

Tenon loads `config.yml` from the classpath root plus an optional environment-specific profile file. `ConfigLoader` parses the merged result into `AppConfig` (application settings), a property map (for `Environment` / `@Value` / conditional annotations) and `LoggingConfig`; each extension module reads its own subsection from the same merged source.

## Configuration files and profiles

`ConfigResources` resolves the active YAML sources before any loader reads them:

1. **Base file**: `config.yml` on the classpath, or an external file specified by `config.path`.
2. **Profile file**: when `app.env` is `dev`, `config-dev.yml` is loaded next to the base file (or on the classpath for the classpath base). The profile map is deep-merged over the base map: nested maps merge recursively, while scalars and lists from the profile replace the base values.
3. **Strict check**: if `app.env` is declared but the profile file is missing, startup fails with an `IllegalStateException` naming the missing file. An explicitly specified external `config.path` that is missing also fails startup. A missing classpath `config.yml` with no `config.path` keeps using defaults.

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

`app.env` can also be set externally (`--app.env=prod`, `-Dapp.env=prod`, `APP_ENV=prod`), which selects `config-prod.yml` instead. If the base file already is the profile-specific file (for example `-Dconfig.path=/opt/config-dev.yml` with `app.env=dev`), no second profile file is loaded.

### External config file

Specify the base file with any of these forms:

```bash
java -Dconfig.path=/opt/tenon/config.yml -jar app.jar
java -jar app.jar --config.path=/opt/tenon/config.yml
java -jar app.jar --config.path /opt/tenon/config.yml
java -jar app.jar -Dconfig.path=/opt/tenon/config.yml
CONFIG_PATH=/opt/tenon/config.yml java -jar app.jar
java -jar app.jar --config.path=classpath:config.yml
```

With `-Dconfig.path=/opt/tenon/config.yml` and `app.env=dev`, the profile file is resolved as `/opt/tenon/config-dev.yml`. A relative file name without a directory also falls back to the classpath.

## Full configuration example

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

See [Configuration keys](/reference/config) and the corresponding feature chapters for each field.

## Configuration sections

| Node | Consumer | Purpose |
| --- | --- | --- |
| `app` | `ConfigLoader` → `AppConfig` | App name, port, environment |
| `server.undertow` / `server.tomcat` | `ConfigLoader` → `ServerConfig` | Container-specific thread, buffer and timeout settings |
| `web.multipart` | `MultipartConfig` | Upload switch, size limits, disk threshold and directory |
| `web.serialization` | `SerializationConfig` | Jackson serialization behavior |
| `web.cors` | `tenon-web-cors` | Cross-origin whitelist and paths |
| `web.i18n` | `tenon-web-i18n` | Locales, message resources, inline messages |
| `web.validator` | `tenon-web-validator` | Validation switch, fail-fast, groups |
| `web.static` | `tenon-web-static` | Static resource paths and locations |
| `web.security.shiro` / `web.shiro` | `tenon-web-security-shiro` | Users, roles, filter chains |
| `logging` | `tenon-log-logback` | Logger levels and appenders |
| `datasource` (top level) | `tenon-data-mybatis` | Multiple datasources and their MyBatis settings |

::: tip Key naming
The framework accepts both **kebab-case** and **camelCase** (e.g. `date-format` / `dateFormat`, `max-age` / `maxAge`). Prefer consistent kebab-case in YAML.
:::

## Placeholders

String values support `${key}` and `${key:defaultValue}`, including **nested placeholders**:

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

Resolution details:

- Multi-level nesting is supported and expanded layer by layer; default values may themselves contain placeholders.
- When a key is undefined and has no default, the original text is kept rather than throwing.
- Placeholder resolution happens before external overrides, so a leaf overridden by an environment variable wins.
- `Environment.resolvePlaceholders(text)` reuses the same resolution in business code.

## Override precedence

Highest to lowest:

```text
@TenonTest(properties = ...)   (test context only)
        ↓
main method arguments (--key=value / -Dkey=value / key=value …)
        ↓
JVM system properties (-Dkey=value)
        ↓
environment variables (APP_PORT, APP_ENV …)
        ↓
config.yml + config-<app.env>.yml merged values
```

**Only keys that already exist in the merged configuration files can be implicitly overridden** — an environment variable cannot inject a config leaf that no file declares.

### Environment variable naming

Uppercase the dotted path and replace dots and dashes with underscores: `app.port` → `APP_PORT`, `web.multipart.max-file-size` → `WEB_MULTIPART_MAX_FILE_SIZE`. A same-name environment variable implicitly overrides the corresponding scalar leaf.

```bash
APP_PORT=9090 WEB_CORS_ENABLED=false java -jar app.jar
```

### main argument forms

```bash
java -jar app.jar --app.port=9090
java -jar app.jar --app.port 9090
java -jar app.jar -Dapp.port=9090
java -jar app.jar -Dapp.port 9090
java -jar app.jar app.port=9090
```

### Test properties

```java
@TenonTest(properties = {"app.port=19090", "web.cors.enabled=false"})
class PortOverrideTest { /* ... */ }
```

Properties are restored after the test, so other test contexts are unaffected. See [Testing](/guide/testing).

## Reading config in code

```java
@Inject private Environment env;   // or appContext.getEnvironment()

String name = env.getProperty("app.name");
String port = env.getProperty("app.port", "8080");
String text = env.resolvePlaceholders("${app.name}-${app.env:dev}");
```

Field injection uses `@Value("${key}")`:

```java
@Component
public class GreetingService {
    @Value("${app.name}")
    private String appName;

    @Value("${app.port:8080}")
    private int port;
}
```

`@Value` also works on `@Bean` method parameters; other parameters are injected by Guice.

## Common mistakes

| Mistake | Correct approach |
| --- | --- |
| Assuming environment variables can add new keys | Declare the leaf in `config.yml` first, then it can be implicitly overridden |
| Putting a `web` subsection under `app` | `web` and `datasource` are both **top-level** nodes |
| Using `javax.*` or legacy config keys | Use `jakarta.*` throughout; key names follow this chapter |
| Writing sizes as bare numbers other than `1048576` | Sizes accept readable units like `1MB` / `10 MB` (`SizeUtils`) |

## Next steps

- [IOC and DI](/guide/ioc): how conditional annotations read these properties
- [Configuration keys](/reference/config): default value tables for every key
