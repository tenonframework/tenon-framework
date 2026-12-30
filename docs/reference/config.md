# Configuration keys

Configuration lives in `config.yml` at the classpath root (or an external file passed via `-Dconfig.path` / `--config.path`) plus an optional `config-<app.env>.yml` profile file deep-merged over it. String values support `${key}` / `${key:defaultValue}` and nested placeholders; scalar leaves can be overridden by same-name test properties, CLI arguments, system properties and environment variables (see [Configuration](/guide/configuration)). kebab-case and camelCase keys are mostly equivalent.

## app

| Key | Type | Default | Description |
| --- | --- | --- | --- |
| `app.name` | string | `tenon-app` | App name, usable in log path placeholders |
| `app.port` | int | `8080` | HTTP listening port |
| `app.env` | string | `dev` | Environment identifier for conditional annotations |

## server.undertow

Applied only when the `undertow` provider is active. See [Pluggable server SPI](/guide/web/server).

| Key | Type | Default | Description |
| --- | --- | --- | --- |
| `server.undertow.io-threads` | int | `max(2, CPU cores)` | XNIO IO thread count |
| `server.undertow.worker-threads` | int | `max(4, CPU×2)` | XNIO worker thread count |
| `server.undertow.buffer-size` | int / size | `16KB` | Buffer size in bytes or with `B`/`KB`/`MB` suffix |

## server.tomcat

Applied only when the `tomcat` provider is active.

| Key | Type | Default | Description |
| --- | --- | --- | --- |
| `server.tomcat.max-threads` | int | `max(4, CPU×2)` | Connector maximum worker threads |
| `server.tomcat.min-spare-threads` | int | `min(4, max(2, maxThreads))` | Connector minimum spare threads |
| `server.tomcat.connection-timeout` | int | `20000` | Connection timeout in milliseconds |
| `server.tomcat.keep-alive-timeout` | int | `30000` | Keep-alive timeout in milliseconds |
| `server.tomcat.processor-cache` | int | `500` | Cached processor count |

## web.multipart

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Upload switch |
| `max-file-size` | `1MB` | Single file limit |
| `max-request-size` | `10MB` | Whole request limit |
| `file-size-threshold` | `0` | Disk threshold (0 = all files to disk) |
| `location` | `/tmp/tenon-upload` | Temp directory |

## web.serialization

| Key | Default | Description |
| --- | --- | --- |
| `dateFormat` | `yyyy-MM-dd HH:mm:ss` | Date format |
| `timeZone` | `GMT+8` | Timezone |
| `dateAsMillisecond` | `false` | Dates as epoch milliseconds |
| `longAsString` | `false` | Write long as string |
| `boolAsInt` | `false` | Booleans as 1/0 |
| `enumAsName` | `false` | Write enum name (default ordinal) |
| `nullAsWriteable` | `false` | Write all null properties |
| `nullStringAsEmpty` | `false` | null string → `""` |
| `nullBoolAsFalse` | `false` | null boolean → `false` |
| `nullNumberAsZero` | `false` | null number → `0` |
| `nullArrayAsEmpty` | `false` | null collection → `[]` |

## web.websocket

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Register discovered `@ServerEndpoint` classes (requires the matching `tenon-server-*-websocket` extension) |
| `max-text-message-buffer-size` | `8192` | Default text message buffer size in bytes |
| `max-binary-message-buffer-size` | `8192` | Default binary message buffer size in bytes |
| `max-session-idle-timeout` | `0` | Default session idle timeout in milliseconds (`0` = container default) |
| `async-send-timeout` | `0` | Default async send timeout in milliseconds (`0` = container default) |

## web.cors

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `allowed-origins` | empty | Allowed origins |
| `allowed-methods` | `GET, POST, PUT, DELETE, OPTIONS` | Allowed methods |
| `allowed-headers` | empty | Allowed request headers |
| `exposed-headers` | empty | Exposed response headers |
| `allow-credentials` | `false` | Allow credentials |
| `max-age` | `1800` | Preflight cache seconds |
| `path-patterns` | `/**` | Applicable paths (Ant) |

## web.i18n

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `default-locale` | `zh-CN` | Default locale |
| `supported-locales` | empty | Supported locales |
| `locale-param` | `lang` | Query parameter name |
| `locale-header` | `Accept-Language` | Request header name |
| `write-content-language` | `true` | Write `Content-Language` |
| `fallback-to-default` | `true` | Fall back to default locale |
| `resources` | empty | Classpath message resources |
| `messages` | empty | Inline messages (take priority) |

## web.validator

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `fail-fast` | `false` | Return only the first violation |
| `groups` | empty | Validation group class names |

## web.static

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `path-pattern` | `/**` | URL prefix (Ant) |
| `cache-seconds` | `0` | `Cache-Control: max-age`; 0 means no header |
| `locations` | `classpath:/static/**` | Resource location list |

## web.security.shiro (alias `web.shiro`)

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Switch |
| `login-url` | null | Redirect when not logged in |
| `unauthorized-url` | null | Redirect when unauthorized |
| `session-cookie-name` | `TENONSESSIONID` | Session cookie |
| `session-timeout` | `1800000` | Session timeout in milliseconds |
| `users` | empty | `username` / `password` / `roles` / `permissions` |
| `roles` | empty | Role → permission mapping |
| `filter-chains` | empty | Ant path → `anon,authc,user,guest,logout,roles[],perms[]` |

## doc.swagger (`tenon-doc-swagger`)

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `false` | Opt-in switch for OpenAPI 3.1 generation (`enabled: true` to serve `/v3/api-docs`) |
| `path` | `/v3/api-docs` | GET endpoint serving the document |
| `format` | `json` | `json` or `yaml` |
| `pretty` | `true` | Pretty-print the document |
| `title` / `summary` / `version` | `${app.name} API` / null / `1.0.0` | `info` metadata (`summary` is 3.1 only) |
| `description` / `terms-of-service` | null | `info.description` / `info.termsOfService` |
| `contact.{name,url,email}` | null | `info.contact` |
| `license.{name,url,identifier}` | null | `info.license` (`identifier` is 3.1 SPDX) |
| `servers` | empty | List of server URLs |
| `include-paths` / `exclude-paths` | empty | Ant patterns selecting documented routes |
| `tags` | empty | Tag name → description map |
| `security` / `security-schemes` | empty | Global requirements and `components.securitySchemes` |

See [OpenAPI 3.1 documentation](/guide/extensions/swagger) for annotations and examples.

## doc.swagger-ui (`tenon-doc-swagger-ui`)

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `false` | Opt-in switch for the embedded Swagger UI |
| `path` | `/swagger-ui` | Path prefix serving the UI |
| `doc-path` | `doc.swagger.path` or `/v3/api-docs` | OpenAPI document URL loaded by the UI |
| `title` | `Swagger UI` | Browser page title |
| `cache-seconds` | `3600` | `Cache-Control: max-age` for bundled assets (`0` disables caching) |
| `deep-linking` | `true` | Swagger UI `deepLinking` option |
| `try-it-out-enabled` | `true` | Swagger UI `tryItOutEnabled` option |
| `persist-authorization` | `false` | Swagger UI `persistAuthorization` option |
| `doc-expansion` | `list` | Swagger UI `docExpansion` (`none`, `list`, `full`) |

See [Embedded Swagger UI](/guide/extensions/swagger-ui) for details.

## rpc

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Enable remote client proxies |
| `timeout-millis` | `3000` | Default deadline in milliseconds |
| `retries` | `2` | Retries after the initial attempt |
| `retry-delay-millis` | `100` | Fixed delay between retries |
| `retry-on` | `[timeout, connect, unavailable]` | Retryable categories; `all` enables all retryable failures |
| `propagation.enabled` | `true` | Propagate `RpcContext` metadata via `ThreadValue` |
| `propagation.prefix` | `x-tenon-` | Wire prefix for propagated metadata keys |

## rpc.grpc

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Enable the gRPC transport |
| `server-enabled` | `true` | Start the embedded gRPC server on context refresh |
| `server-host` | `0.0.0.0` | Server bind host |
| `server-port` | `50051` | Server bind port |
| `client-target` | `localhost:50051` | Client channel target when no registry is bound |
| `advertise-host` | auto-detected | Host published to the registry |
| `registry-enabled` | `true` | Publish `@RpcService` instances to `ServiceRegistry` |
| `discovery-enabled` | `true` | Resolve client targets via `ServiceRegistry` |
| `max-inbound-message-size` | `4194304` | Maximum gRPC message size in bytes |
| `use-tls` | `false` | Use TLS for client channels |
| `shutdown-timeout-seconds` | `5` | Graceful shutdown wait |
| `server-executor` | `virtual` | Business executor: `virtual`, `fixed` or `direct` |
| `server-executor-threads` | `0` | Max fixed/fallback business threads; `0` auto-sizes |
| `compression` | `none` | Message compression: `none` or `gzip` |

## rpc.etcd

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Bind the etcd registry when `tenon-rpc-registry-etcd` is present |
| `endpoints` | `[http://127.0.0.1:2379]` | etcd v3 client endpoints |
| `prefix` | `/tenon/rpc` | Key prefix for registered instances |
| `ttl-seconds` | `15` | Lease TTL in seconds |
| `connect-timeout-millis` | `3000` | etcd client connect / operation timeout |
| `refresh-interval-seconds` | `5` | Periodic cache convergence interval |
| `user` / `password` | `""` | Optional etcd authentication credentials |

## plugin (`tenon-plugin`)

Top-level `plugin` section read by `App.start`; see [Runtime plugins](/guide/plugins).

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `false` | Opt-in switch: whether to create a `PluginManager` and allow loading plugins |
| `dir` | `plugins` | Plugin jar directory (relative to the working directory, or absolute) |
| `auto-start` / `autoStart` | `true` | Load every `*.jar` in `dir` at startup |
| `unload-timeout` / `unloadTimeout` | `10000` | Milliseconds to wait for in-flight calls while unloading |
| `child-first-packages` / `childFirstPackages` | `[]` | Package prefixes loaded child-first (YAML list or comma-separated) |

## logging

| Key | Default | Description |
| --- | --- | --- |
| `logging.logger."root".level` | `INFO` | Root level |
| `logging.logger."<package>".level` | — | Level for a package |
| `appender.console.enable` | `true` | Console switch |
| `appender.console.level` | `INFO` | Console level |
| `appender.file.enable` | `false` | File switch |
| `appender.file.name` | — | Path (supports `${app.name}`) |
| `appender.file.level` | `INFO` | File level |
| `appender.file.extension` | `.log` | Extension |
| `appender.file.maxFileSize` | `10MB` | Rolling size |
| `appender.file.maxHistory` | `7` | Files retained |

## datasource (top level)

| Key | Description |
| --- | --- |
| `datasource.<name>.main` | Whether it is the primary datasource |
| `driver` / `url` / `username` / `password` | JDBC info |
| `pool-name` / `maximum-pool-size` / `minimum-idle` | HikariCP settings |
| `mybatis.enabled` | Whether to build a factory |
| `mybatis.map-underscore-to-camel-case` | Underscore to camel case mapping |
| `mybatis.mapper-packages` | Mapper interface packages |
| `mybatis.mapper-locations` | XML glob patterns |
| `mybatis.type-aliases-packages` | Type alias packages |

## Environment variable naming

Uppercase the dotted path and replace dots and dashes with underscores:

```text
app.port                     → APP_PORT
server.undertow.io-threads    → SERVER_UNDERTOW_IO_THREADS
server.tomcat.max-threads     → SERVER_TOMCAT_MAX_THREADS
web.multipart.max-file-size  → WEB_MULTIPART_MAX_FILE_SIZE
```

::: warning Only existing keys can be overridden
External values can only override scalar leaves **already declared** in `config.yml`; they cannot create new config keys.
:::

## Next steps

- [Configuration](/guide/configuration)
- [Annotations](/reference/annotations)
- [Core API](/reference/api)
