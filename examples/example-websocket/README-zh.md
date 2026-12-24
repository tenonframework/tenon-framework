# example-websocket

Tenon 的 WebSocket 可运行示例：演示 WebSocket 端点与普通 MVC 路由共用同一个 Netty 端口，以及 `@Component` 与 `@Bean` 两种端点发现方式、会话属性、广播和由 `tenon-web-static` 提供的浏览器客户端。

## 运行环境

- 运行时 Java 17+（编译基线 `--release 17`）；Java 25 额外启用虚拟线程与 `ThreadValue` 的 `ScopedValue` 后端。
- Maven 3.8+ 用于构建。

## 目录结构

```text
src/main/java/com/example/websocket/
  Main.java                               App.start(Main.class, args)
  config/WebSocketBeans.java              @Config + @Bean 注册端点
  controller/StatusController.java        MVC 路由 GET /api/status
  endpoint/ChatEndpoint.java              @Component 端点 /ws/chat（广播）
  endpoint/EchoEndpoint.java              普通 WebSocketHandler /ws/echo
src/main/resources/
  config.yml                              web.websocket + web.static 配置
  static/index.html                       浏览器客户端
```

## 运行

在项目根目录执行：

```bash
mvn clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# 可选：命令行覆盖端口
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar --app.port=9090
```

也可在 IDE 中直接运行 `com.example.websocket.Main`。`*-all.jar` 由 `maven-shade-plugin` 配合 `ServicesResourceTransformer` 生成，确保 `tenon-aop`、`tenon-web-static`、`tenon-web-websocket` 的 `TenonModuleProvider` SPI 描述文件被合并。

## 体验方式

用两个浏览器标签页打开 <http://localhost:8080/index.html>，选择 `/ws/chat`，点击 **Connect** 后互发消息。握手使用 `web.websocket.subprotocols` 中声明的 `chat` 子协议。

```text
GET  http://localhost:8080/index.html     浏览器客户端（tenon-web-static）
GET  http://localhost:8080/api/status     MVC 路由，返回会话数
WS   ws://localhost:8080/ws/chat          子协议 "chat"；聊天 + 广播
WS   ws://localhost:8080/ws/echo          文本 -> "echo:<text>"，二进制回显，ping -> pong
```

聊天文本命令：

| 命令 | 行为 |
| --- | --- |
| `/name Alice` | 设置昵称，保存在 `session.getAttributes()` 中 |
| `/count` | 返回 `/ws/chat` 的在线数 `online:<n>` |
| 其它文本 | 向所有 `/ws/chat` 会话广播 `chat:<昵称>:<文本>` |

连接与断开时分别广播 `join:<昵称>` 和 `leave:<昵称>`；二进制帧原样回发给发送者，收到 ping 帧时回复 pong。

## 实现要点

- `web.websocket.check-starts-with: true` 使 `/ws/chat` 与 `/ws/echo` 共用 `/ws` 握手前缀；端点自身的 `getPath()` 由 `PathMatcher.antMatch` 匹配。
- 框架发现容器中所有可赋值给 `WebSocketHandler` 的 bean，因此 `@Component` 的 `ChatEndpoint` 与 `@Bean` 返回的 `EchoEndpoint` 都会生效。
- `WebSocketSessionRegistry` 是单例，注入即可广播或查询会话；`StatusController` 通过 HTTP 读取同一个注册表。
- `web.websocket.handle-close-frames: false`（默认）让框架回复 close 帧，同时把真实状态码与原因传给 `onClose`。
- 回调运行在业务线程池的 `ThreadValue.scope().run(...)` 内（`dispatch-to-business-pool: true`），不阻塞 Netty EventLoop；端点实例被所有连接共享，必须保证线程安全。
- `web.static` 将 `classpath:/static/**` 映射到 `/**`；静态模块不提供目录索引，`/` 会返回 404，请直接访问 `/index.html`。

## 相关文档

- [WebSocket](../../docs/zh/guide/extensions/websocket.md)
- [示例工程导览](../../docs/zh/guide/examples.md)
- [静态资源](../../docs/zh/guide/extensions/static.md)
