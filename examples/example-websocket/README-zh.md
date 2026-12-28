# example-websocket

Tenon 的 Jakarta WebSocket（JSR-356）可运行示例：演示标准 `@ServerEndpoint` 端点自动发现、
回显与聊天广播、与 MVC 路由共享会话注册表，以及由 `tenon-web-static` 提供的浏览器客户端；
WebSocket 端点与普通 HTTP 路由复用同一端口。

## 运行环境

- 运行时 Java 17+（编译基线 `--release 17`）；Java 25 额外启用虚拟线程与 `ThreadValue` 的
  `ScopedValue` 后端。
- Maven 3.8+ 用于构建。

## 目录结构

```text
src/main/java/com/example/websocket/
  Main.java                               App.start(Main.class, args)
  controller/StatusController.java        MVC 路由 GET /api/status
  endpoint/EchoEndpoint.java              @ServerEndpoint("/ws/echo")
  endpoint/ChatEndpoint.java              @ServerEndpoint("/ws/chat") 广播聊天
src/main/resources/
  config.yml                              web.websocket + web.static 配置
  static/index.html                       浏览器客户端
```

## 运行

在项目根目录执行（默认 provider 为 Undertow）：

```bash
mvn clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# 可选：命令行覆盖端口
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar --app.port=9090
```

通过 Maven profile 切换到 Tomcat（仅引入 Tomcat provider 及其 WebSocket 扩展）：

```bash
mvn -Ptomcat clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
```

也可在 IDE 中直接运行 `com.example.websocket.Main`，按需要选择 provider 依赖。`*-all.jar`
由 `maven-shade-plugin` 配合 `ServicesResourceTransformer` 生成，确保 `TenonModuleProvider` 与
`ServerExtension` 的 SPI 描述文件被合并。

## 体验方式

用两个浏览器标签页打开 <http://localhost:8085/index.html>，选择 `/ws/chat`，点击
**Connect** 后互发消息。

```text
GET  http://localhost:8085/index.html     浏览器客户端（tenon-web-static）
GET  http://localhost:8085/api/status     MVC 路由，返回会话数
WS   ws://localhost:8085/ws/chat          聊天 + 广播
WS   ws://localhost:8085/ws/echo          文本 -> "echo:<text>"，二进制回显
```

聊天文本命令：

| 命令 | 行为 |
| --- | --- |
| `/name Alice` | 设置昵称，保存在 `session.getUserProperties()` 中 |
| `/count` | 返回 `/ws/chat` 的在线数 `online:<n>` |
| 其它文本 | 向所有 `/ws/chat` 会话广播 `chat:<昵称>:<文本>` |

连接与断开时分别广播 `join:<昵称>` 和 `leave:<昵称>`。

## 实现要点

- WebSocket 按需加载：引入 `tenon-server-undertow-websocket` 或
  `tenon-server-tomcat-websocket` 才会带入 `tenon-server-websocket` 与容器的 JSR-356 实现，
  通过 `META-INF/services/org.tenonframework.server.ServerExtension` 激活。
- `App.start()` 以反射方式扫描主类所在包下的 `@ServerEndpoint` 类，因此 `tenon-app` 无需
  编译期依赖 WebSocket API，业务只需使用标准 Jakarta 注解。
- JSR-356 端点由容器实例化，不经过 Guice：通过 `WebSocketSessionRegistry.global()` 与
  HTTP 控制器、停机钩子共享会话；单连接状态放在 `session.getUserProperties()` 中。
- `web.websocket` 配置（`enabled`、缓冲区大小、空闲超时、异步发送超时）从共享启动配置根读取，
  并应用到容器的 `ServerContainer`。
- Undertow 在 MVC 分发器之前分流 Upgrade 请求，Tomcat 通过 `WsSci` 处理，普通 HTTP 吞吐
  不受影响；停机时以 1001 关闭所有在线会话。
- `web.static` 将 `classpath:/static/**` 映射到 `/**`；静态模块不提供目录索引，`/` 会返回
  404，请直接访问 `/index.html`。

## 相关文档

- [服务端 Provider](../../docs/zh/guide/web/server.md)
- [配置参考](../../docs/zh/reference/config.md)
