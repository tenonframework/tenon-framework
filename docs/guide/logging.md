# Logging

The framework provides two layers: the logging adapter in `tenon-core` and the YAML-driven Logback backend in `tenon-log-logback`.

## Logging in code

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

`Log` / `LogFactory` is a lightweight facade; `Slf4jLog` bridges it to SLF4J. Business code does not depend on the Logback API directly, so swapping the backend does not affect callers.

## YAML configuration

The `logging` node is parsed by `ConfigLoader.loadLogging()` into `LoggingConfig` and applied in `App.start()`:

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

### logger node

| Key | Description |
| --- | --- |
| `"root"` | Root logger level |
| Package name (e.g. `"com.example"`) | Level for that package; quote it to avoid YAML parsing issues |

### appender.console

| Key | Description |
| --- | --- |
| `enable` | Enable console output |
| `level` | Appender level |

### appender.file

| Key | Default | Description |
| --- | --- | --- |
| `enable` | `false` | Enable file output |
| `name` | — | Log file path (without extension), supports the `${app.name}` placeholder |
| `level` | `INFO` | Appender level |
| `extension` | `.log` | File extension |
| `maxFileSize` | `10MB` | Max size of a single file, triggers rolling |
| `maxHistory` | `7` | Number of history files to keep |

`LogbackConfigurator` builds `RollingFileAppender` and `ConsoleAppender` from `LoggingConfig` and sets package levels from `LoggerConfig`.

::: tip Placeholders
`name: "logs/${app.name}"` uses the same placeholder resolution as `config.yml`, so different environments automatically write to different log files.
:::

## Common setups

| Scenario | Recommendation |
| --- | --- |
| Local development | `console.enable=true`, `root=INFO`, business package `DEBUG` |
| Production | `console.enable=false`, `file.enable=true`, size `maxFileSize` / `maxHistory` to your disk budget |
| Troubleshooting framework issues | Temporarily set `org.tenonframework` to `DEBUG`; note HikariCP DEBUG output is very verbose |
| Container environment | Console only, let the platform collect stdout |

## Next steps

- [Configuration](/guide/configuration)
- [Configuration keys](/reference/config)
