# 日志

框架提供两层日志能力：`tenon-core` 的日志适配层，以及 `tenon-log-logback` 的 YAML 驱动 Logback 后端。

## 代码里打日志

```java
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

@Component
public class UserService {
    private static final Log LOG = LogFactory.getLog(UserService.class);

    public User find(long id) {
        LOG.debug("loading user {}", id);
        LOG.info("user loaded");
        return ...;
    }
}
```

`Log` / `LogFactory` 是轻量门面，`Slf4jLog` 把它桥接到 SLF4J；业务代码不直接依赖 Logback API，替换后端不影响调用方。

## YAML 配置

`logging` 节点由 `ConfigLoader.loadLogging()` 解析为 `LoggingConfig`，在 `App.start()` 中应用：

```yaml
logging:
  logger:
    "root":
      level: INFO
    "com.example":
      level: DEBUG
    "org.tenonframework.web":
      level: WARN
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
```

### logger 节点

| 键 | 说明 |
| --- | --- |
| `"root"` | 根 logger 级别 |
| 包名（如 `"com.example"`） | 指定包的级别，需加引号避免 YAML 解析问题 |

### appender.console

| 键 | 说明 |
| --- | --- |
| `enable` | 是否启用控制台输出 |
| `level` | appender 级别 |

### appender.file

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enable` | `false` | 是否启用文件输出 |
| `name` | — | 日志文件路径（不含扩展名），支持 `${app.name}` 占位符 |
| `level` | `INFO` | appender 级别 |
| `extension` | `.log` | 文件扩展名 |
| `maxFileSize` | `10MB` | 单文件大小上限，触发滚动 |
| `maxHistory` | `7` | 保留的历史文件数 |

`LogbackConfigurator` 依据 `LoggingConfig` 构建 `RollingFileAppender` 与 `ConsoleAppender`，并按 `LoggerConfig` 设置各包级别。

::: tip 占位符
`name: "logs/${app.name}"` 会走与 `config.yml` 相同的占位符解析，所以不同环境可以自动落到不同日志文件。
:::

## 常见做法

| 场景 | 建议 |
| --- | --- |
| 本地开发 | `console.enable=true`，`root=INFO`，业务包 `DEBUG` |
| 生产 | `console.enable=false`，`file.enable=true`，`maxFileSize`/`maxHistory` 按磁盘预算设置 |
| 排查框架问题 | 临时把 `org.tenonframework` 设为 `DEBUG`，注意 HikariCP 的 DEBUG 输出很啰嗦 |
| 容器环境 | 只开 console，让平台采集 stdout |

## 下一步

- [配置体系](/zh/guide/configuration)
- [配置项速查](/zh/reference/config)
