# 配置项速查

配置写在 classpath 根下的 `config.yml`（或通过 `-Dconfig.path` / `--config.path` 指定的外部文件），并可选叠加深度合并的 `config-<app.env>.yml` profile 文件。字符串值支持 `${key}` / `${key:defaultValue}` 与嵌套占位符；标量叶子可被同名的测试属性、CLI 参数、系统属性、环境变量覆盖（详见 [配置体系](/zh/guide/configuration)）。kebab-case 与 camelCase 键名大多等价。

## app

| 键 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `app.name` | string | `tenon-app` | 应用名，可用于日志路径占位符 |
| `app.port` | int | `8080` | HTTP 监听端口 |
| `app.env` | string | `dev` | 环境标识，供条件注解使用 |

## server.undertow

仅在启用 `undertow` provider 时生效。详见[可插拔服务端 SPI](/zh/guide/web/server)。

| 键 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `server.undertow.io-threads` | int | `max(2, CPU 核数)` | XNIO IO 线程数 |
| `server.undertow.worker-threads` | int | `max(4, CPU×2)` | XNIO worker 线程数 |
| `server.undertow.buffer-size` | int / 大小 | `16KB` | 缓冲区大小（字节数或 `B`/`KB`/`MB` 后缀） |

## server.tomcat

仅在启用 `tomcat` provider 时生效。

| 键 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `server.tomcat.max-threads` | int | `max(4, CPU×2)` | Connector 最大工作线程数 |
| `server.tomcat.min-spare-threads` | int | `min(4, max(2, maxThreads))` | Connector 最小空闲线程数 |
| `server.tomcat.connection-timeout` | int | `20000` | 连接超时（毫秒） |
| `server.tomcat.keep-alive-timeout` | int | `30000` | Keep-alive 超时（毫秒） |
| `server.tomcat.processor-cache` | int | `500` | 请求处理器缓存数量 |

## web.multipart

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 上传开关 |
| `max-file-size` | `1MB` | 单文件上限 |
| `max-request-size` | `10MB` | 请求上限 |
| `file-size-threshold` | `0` | 落盘阈值（0 全部落盘） |
| `location` | `/tmp/tenon-upload` | 临时目录 |

## web.serialization

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `dateFormat` | `yyyy-MM-dd HH:mm:ss` | 日期格式 |
| `timeZone` | `GMT+8` | 时区 |
| `dateAsMillisecond` | `false` | 日期改 epoch 毫秒 |
| `longAsString` | `false` | long 写字符串 |
| `boolAsInt` | `false` | 布尔写 1/0 |
| `enumAsName` | `false` | 枚举写名称（默认 ordinal） |
| `nullAsWriteable` | `false` | 写出全部 null 属性 |
| `nullStringAsEmpty` | `false` | null 字符串 → `""` |
| `nullBoolAsFalse` | `false` | null 布尔 → `false` |
| `nullNumberAsZero` | `false` | null 数字 → `0` |
| `nullArrayAsEmpty` | `false` | null 集合 → `[]` |

## web.websocket

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否注册扫描到的 `@ServerEndpoint` 端点（需引入对应 `tenon-server-*-websocket` 扩展模块） |
| `max-text-message-buffer-size` | `8192` | 默认文本消息缓冲区大小（字节） |
| `max-binary-message-buffer-size` | `8192` | 默认二进制消息缓冲区大小（字节） |
| `max-session-idle-timeout` | `0` | 默认会话空闲超时（毫秒，`0` 表示容器默认） |
| `async-send-timeout` | `0` | 默认异步发送超时（毫秒，`0` 表示容器默认） |

## web.cors

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `allowed-origins` | 空 | 允许的来源 |
| `allowed-methods` | `GET, POST, PUT, DELETE, OPTIONS` | 允许的方法 |
| `allowed-headers` | 空 | 允许的请求头 |
| `exposed-headers` | 空 | 暴露的响应头 |
| `allow-credentials` | `false` | 允许凭证 |
| `max-age` | `1800` | 预检缓存秒数 |
| `path-patterns` | `/**` | 生效路径（Ant） |

## web.i18n

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `default-locale` | `zh-CN` | 默认语言 |
| `supported-locales` | 空 | 支持的语言 |
| `locale-param` | `lang` | 查询参数名 |
| `locale-header` | `Accept-Language` | 请求头名 |
| `write-content-language` | `true` | 写 `Content-Language` |
| `fallback-to-default` | `true` | 回落默认语言 |
| `resources` | 空 | classpath 消息资源 |
| `messages` | 空 | 内联消息（优先） |

## web.validator

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `fail-fast` | `false` | 只返回首条违规 |
| `groups` | 空 | 校验分组类名 |

## web.static

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `path-pattern` | `/**` | URL 前缀（Ant） |
| `cache-seconds` | `0` | `Cache-Control: max-age`；0 不写 |
| `locations` | `classpath:/static/**` | 资源位置列表 |

## web.security.shiro（别名 `web.shiro`）

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 开关 |
| `login-url` | null | 未登录重定向 |
| `unauthorized-url` | null | 无权限重定向 |
| `session-cookie-name` | `TENONSESSIONID` | 会话 cookie |
| `session-timeout` | `1800000` | 会话超时（毫秒） |
| `users` | 空 | `username` / `password` / `roles` / `permissions` |
| `roles` | 空 | 角色 → 权限映射 |
| `filter-chains` | 空 | Ant 路径 → `anon,authc,user,guest,logout,roles[],perms[]` |

## doc.swagger（`tenon-doc-swagger`）

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `false` | 显式开启开关：是否启用 OpenAPI 3.1 文档生成（需 `enabled: true` 才提供 `/v3/api-docs`） |
| `path` | `/v3/api-docs` | 提供文档的 GET 端点 |
| `format` | `json` | `json` 或 `yaml` |
| `pretty` | `true` | 是否格式化输出 |
| `title` / `summary` / `version` | `${app.name} API` / null / `1.0.0` | `info` 元信息（`summary` 为 3.1 新增） |
| `description` / `terms-of-service` | null | `info.description` / `info.termsOfService` |
| `contact.{name,url,email}` | null | `info.contact` |
| `license.{name,url,identifier}` | null | `info.license`（`identifier` 为 3.1 SPDX 标识） |
| `servers` | 空 | 服务器地址列表 |
| `include-paths` / `exclude-paths` | 空 | 筛选纳入文档路由的 Ant 模式 |
| `tags` | 空 | 标签名到描述的映射 |
| `security` / `security-schemes` | 空 | 全局安全要求与 `components.securitySchemes` |

注解与示例见 [OpenAPI 3.1 文档](/zh/guide/extensions/swagger)。

## doc.swagger-ui（`tenon-doc-swagger-ui`）

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `false` | 显式开启开关：是否启用内嵌 Swagger UI |
| `path` | `/swagger-ui` | UI 访问路径前缀 |
| `doc-path` | `doc.swagger.path` 或 `/v3/api-docs` | UI 加载的 OpenAPI 文档地址 |
| `title` | `Swagger UI` | 浏览器页面标题 |
| `cache-seconds` | `3600` | 内嵌静态资源缓存秒数（`0` 表示不缓存） |
| `deep-linking` | `true` | Swagger UI `deepLinking` 选项 |
| `try-it-out-enabled` | `true` | Swagger UI `tryItOutEnabled` 选项 |
| `persist-authorization` | `false` | Swagger UI `persistAuthorization` 选项 |
| `doc-expansion` | `list` | Swagger UI `docExpansion`（`none`、`list`、`full`） |

详见 [内嵌 Swagger UI](/zh/guide/extensions/swagger-ui)。

## rpc

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 启用远程客户端代理 |
| `timeout-millis` | `3000` | 默认调用截止时间（毫秒） |
| `retries` | `2` | 首次尝试之外的重试次数 |
| `retry-delay-millis` | `100` | 重试固定间隔 |
| `retry-on` | `[timeout, connect, unavailable]` | 允许重试的失败类别；`all` 表示全部可重试失败 |
| `propagation.enabled` | `true` | 通过 `ThreadValue` 传播 `RpcContext` 元数据 |
| `propagation.prefix` | `x-tenon-` | 元数据传输键前缀 |

## rpc.grpc

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 启用 gRPC 传输 |
| `server-enabled` | `true` | 上下文刷新时启动内嵌 gRPC 服务端 |
| `server-host` | `0.0.0.0` | 服务端绑定地址 |
| `server-port` | `50051` | 服务端绑定端口 |
| `client-target` | `localhost:50051` | 未绑定注册中心时的客户端通道目标 |
| `advertise-host` | 自动探测 | 注册到注册中心的主机名 |
| `registry-enabled` | `true` | 是否将 `@RpcService` 实例发布到 `ServiceRegistry` |
| `discovery-enabled` | `true` | 是否通过 `ServiceRegistry` 解析客户端目标 |
| `max-inbound-message-size` | `4194304` | gRPC 最大消息字节数 |
| `use-tls` | `false` | 客户端通道启用 TLS |
| `shutdown-timeout-seconds` | `5` | 优雅停机等待秒数 |
| `server-executor` | `virtual` | 业务执行器：`virtual`、`fixed` 或 `direct` |
| `server-executor-threads` | `0` | 固定/降级业务线程池最大线程数；`0` 自动计算 |
| `compression` | `none` | 消息压缩：`none` 或 `gzip` |

## rpc.etcd

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 存在 `tenon-rpc-registry-etcd` 时是否绑定 etcd 注册中心 |
| `endpoints` | `[http://127.0.0.1:2379]` | etcd v3 客户端地址列表 |
| `prefix` | `/tenon/rpc` | 服务实例键前缀 |
| `ttl-seconds` | `15` | 租约 TTL（秒） |
| `connect-timeout-millis` | `3000` | etcd 连接与操作超时 |
| `refresh-interval-seconds` | `5` | 本地缓存定期收敛间隔 |
| `user` / `password` | `""` | 可选的 etcd 认证凭据 |

## plugin（`tenon-plugin`）

由 `App.start` 读取的顶格 `plugin` 段，详见[运行时插件](/zh/guide/plugins)。

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `false` | 显式开启开关：是否创建 `PluginManager` 并允许加载插件（默认关闭） |
| `dir` | `plugins` | 插件 jar 目录（相对工作目录或绝对路径） |
| `auto-start` / `autoStart` | `true` | 启动时加载 `dir` 下全部 `*.jar` |
| `unload-timeout` / `unloadTimeout` | `10000` | 卸载等待在途调用的超时毫秒数 |
| `child-first-packages` / `childFirstPackages` | `[]` | 改为 child-first 加载的包前缀列表（YAML 列表或逗号分隔） |

## logging

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `logging.logger."root".level` | `INFO` | 根级别 |
| `logging.logger."<包>".level` | — | 指定包级别 |
| `appender.console.enable` | `true` | 控制台开关 |
| `appender.console.level` | `INFO` | 控制台级别 |
| `appender.file.enable` | `false` | 文件开关 |
| `appender.file.name` | — | 路径（支持 `${app.name}`） |
| `appender.file.level` | `INFO` | 文件级别 |
| `appender.file.extension` | `.log` | 扩展名 |
| `appender.file.maxFileSize` | `10MB` | 滚动大小 |
| `appender.file.maxHistory` | `7` | 保留份数 |

## datasource（顶层）

| 键 | 说明 |
| --- | --- |
| `datasource.<name>.main` | 是否主数据源 |
| `driver` / `url` / `username` / `password` | JDBC 信息 |
| `pool-name` / `maximum-pool-size` / `minimum-idle` | HikariCP 设置 |
| `mybatis.enabled` | 是否构建工厂 |
| `mybatis.map-underscore-to-camel-case` | 下划线转驼峰 |
| `mybatis.mapper-packages` | Mapper 接口包 |
| `mybatis.mapper-locations` | XML 通配模式 |
| `mybatis.type-aliases-packages` | 类型别名包 |

## 环境变量命名

点式路径的点与横线换成下划线并大写：

```text
app.port                     → APP_PORT
server.undertow.io-threads    → SERVER_UNDERTOW_IO_THREADS
server.tomcat.max-threads     → SERVER_TOMCAT_MAX_THREADS
web.multipart.max-file-size  → WEB_MULTIPART_MAX_FILE_SIZE
```

::: warning 只有已存在的键可覆盖
外部值只能覆盖 `config.yml` 中**已经声明**的标量叶子，不能凭空新增配置键。
:::

## 下一步

- [配置体系](/zh/guide/configuration)
- [注解速查](/zh/reference/annotations)
- [核心 API 速查](/zh/reference/api)
