# WebSocket

`tenon-web-websocket` 在 MVC 层使用的同一个 Netty 端口上提供 WebSocket 端点。模块通过 `TenonModuleProvider` SPI 自注册（order 55），贡献一个 `ChannelPipelineCustomizer`，把协议处理器与帧处理器安装在 **`HttpHandler` 之前**，因此普通 HTTP 请求仍照常到达控制器。

## 启用

只需加入依赖，无需配置类；默认即可使用 `/ws` 端点。

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-web-websocket</artifactId>
</dependency>
```

::: tip 可运行示例
`examples/example-websocket` 是完整应用：带广播的聊天端点、通过 `@Bean` 注册的回显端点、`/index.html` 浏览器客户端，以及同端口的 MVC 路由 `/api/status`。详见[示例工程导览](/zh/guide/examples)。
:::

## YAML 配置

```yaml
web:
  websocket:
    enabled: true
    path: /ws
    subprotocols: [chat, json]
    max-frame-size: 65536
    handshake-timeout-millis: 10000
    idle-timeout-seconds: 0
    allowed-origins:
      - "https://app.example.com"
    check-starts-with: true
    drop-pong-frames: true
    handle-close-frames: false
    dispatch-to-business-pool: true
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 为 false 时不向管道添加任何处理器 |
| `path` | `/ws` | 握手路径 |
| `subprotocols` | 空 | 服务端声明的 `Sec-WebSocket-Protocol`，支持 YAML 列表或逗号分隔字符串 |
| `max-frame-size` | `65536` | 单帧最大载荷字节数 |
| `handshake-timeout-millis` | `10000` | 握手超时（毫秒） |
| `idle-timeout-seconds` | `0` | 读空闲超时（秒），`0` 表示不做空闲检测 |
| `allowed-origins` | 空（任意） | 握手 Origin 白名单 |
| `check-starts-with` | `false` | 按前缀匹配握手路径，从而支持 `/ws/chat`、`/ws/system` 等 |
| `drop-pong-frames` | `true` | 由 Netty 消费入站 pong 帧 |
| `handle-close-frames` | `false` | 由 Netty 消费 close 帧，不再投递给端点 |
| `dispatch-to-business-pool` | `true` | 端点回调运行在业务线程池而非事件循环 |

同时支持 kebab-case 与 camelCase 键；每个标量叶子都可通过环境变量、命令行参数或 `@TenonTest(properties = ...)` 按点分路径覆盖（见 [配置体系](/zh/guide/configuration)）。

当多个端点使用一个配置前缀下的不同路径时，必须开启 `check-starts-with: true`。端点路径用 `PathMatcher.antMatch` 匹配，支持 `/ws/**`、`/ws/chat/*` 与精确路径。

## 端点

实现 `WebSocketHandler`，并用 `@Component`（被组件扫描发现）或 `@Bean` 工厂方法声明：

```java
@Component
public class ChatEndpoint implements WebSocketHandler {

    @Override
    public String getPath() {
        return "/ws/chat";
    }

    @Override
    public void onOpen(WebSocketSession session) {
        session.send("welcome " + session.getId());
    }

    @Override
    public void onMessage(WebSocketSession session, WebSocketMessage message) {
        if (message.isText()) {
            session.send("echo:" + message.getText());
        } else if (message.isBinary()) {
            session.send(message.getBytes());
        }
    }

    @Override
    public void onClose(WebSocketSession session, int statusCode, String reason) {
        // 在此释放连接级资源
    }

    @Override
    public void onError(WebSocketSession session, Throwable cause) {
        // 握手未完成时 session 可能为 null
    }
}
```

| 回调 | 触发时机 |
| --- | --- |
| `onOpen` | 握手成功后 |
| `onMessage` | 每个入站帧，包括 close 帧 |
| `onClose` | 连接变为非活跃时，携带关闭状态码与原因 |
| `onError` | 通道报告异常时 |

`getPath()` 返回 `null`（默认）表示端点处理所有握手路径。单个端点抛出的异常会被记录并交给它的 `onError`，不会中断通道或其他端点。

## 会话 API

`WebSocketSession` 封装 Netty 通道，所有写操作都是线程安全的。

| API | 说明 |
| --- | --- |
| `getId()` / `getChannel()` | 稳定会话 id 与底层通道 |
| `getUri()` / `getPath()` / `getSubprotocol()` | 握手 URI（含查询串）、路径（不含查询串）、协商的子协议 |
| `getHeaders()` / `getHeader(name)` | 大小写不敏感、不可变的握手请求头 |
| `isOpen()` / `getRemoteAddress()` | 连接状态与对端地址 |
| `getAttributes()` / `getAttribute(k)` / `setAttribute(k, v)` | 线程安全的会话属性表 |
| `send(String)` / `send(byte[])` | 发送文本 / 二进制帧 |
| `ping()` / `pong()` | 发送控制帧 |
| `close()` / `close(status, reason)` | 发送 close 帧并关闭通道 |

`WebSocketMessage` 是不可变的帧快照，提供 `getType()`（`TEXT`、`BINARY`、`PING`、`PONG`、`CLOSE`）、`getText()`、`getBytes()`（防御性副本）、`getStatusCode()` 与 `getReason()`。

## 广播

`WebSocketSessionRegistry` 以单例绑定到容器，端点可直接注入：

```java
@Component
public class NewsEndpoint implements WebSocketHandler {

    private final WebSocketSessionRegistry registry;

    @Inject
    public NewsEndpoint(WebSocketSessionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void onMessage(WebSocketSession session, WebSocketMessage message) {
        if (message.isText() && message.getText().startsWith("broadcast:")) {
            registry.broadcast("/ws/**", message.getText().substring(10));
        }
    }
}
```

| API | 说明 |
| --- | --- |
| `register` / `unregister` / `find` / `size` | 注册表维护（由框架调用） |
| `sessions()` / `sessions(pattern)` | 会话快照，可按 Ant 路径模式过滤 |
| `broadcast(text)` / `broadcast(bytes)` | 向所有活跃会话发送 |
| `broadcast(pattern, text)` / `broadcast(pattern, bytes)` | 向路径匹配的会话发送 |
| `sendTo(id, text)` | 向单个会话发送 |
| `closeAll()` / `closeAll(status, reason)` | 关闭并注销全部会话 |

## @Bean 配置（优先级更高）

```java
@Config
public class WebSocketBeans {
    @Bean
    public WebSocketConfiguration websocket() {
        return new WebSocketConfiguration()
                .setPath("/socket")
                .setSubprotocols("chat")
                .setMaxFrameSize(1024 * 1024)
                .setIdleTimeoutSeconds(60);
    }
}
```

显式的 `WebSocketConfiguration` bean 优先于 `config.yml` 的 `web.websocket` 段。会话注册表始终由容器注入，端点与配置也从容器中发现。

## 执行模型

默认 `dispatch-to-business-pool: true` 时，`onOpen` / `onMessage` / `onClose` / `onError` 与控制器调用共用业务线程池，每次回调都用 `ThreadValue.scope().run(...)` 包裹（见 [作用域值](/zh/guide/thread-value)），不会阻塞 Netty 事件循环。端点实例被所有连接共享，实现必须线程安全。

仅在 EmbeddedChannel 单元测试中把 `dispatch-to-business-pool` 设为 `false`；此时回调运行在事件循环上，绝不能执行阻塞操作。

## 常见坑

| 坑 | 建议 |
| --- | --- |
| 建议保持 `handle-close-frames: false` | 默认值让框架回复 close 帧，并把状态码 / 原因交给 `onClose`；开启 Netty 的处理会吞掉 close 帧，`onMessage` 收不到 `CLOSE`，`onClose` 只能得到 `1000`。 |
| 对端长期不发数据 | `idle-timeout-seconds` 统计读空闲时间，需要客户端 ping 或关闭空闲检测。 |
| 子协议不匹配 | `subprotocols` 必须包含客户端请求的值，否则协商失败（`getSubprotocol()` 返回 `null`）。 |
| 大消息 | `max-frame-size` 限制单帧大小，超出会导致连接失败。 |
| 路径路由 | `check-starts-with: false` 时只有配置的精确 `path` 能握手，即使端点声明了其他路径。 |
| 认证 | Shiro 拦截器包裹的是 MVC 路由，不作用于 WebSocket 帧；请在 `onOpen` 中基于握手请求头自行认证。 |
| Origin 校验 | `allowed-origins` 是握手期白名单，空列表表示接受任意来源。 |

## 测试

`TenonHttpServer` 会在随机端口启动真实服务，可直接使用 JDK `HttpClient` 的 WebSocket 客户端：

```java
@TenonTest(basePackages = {"com.example.websocket"})
class WebSocketHttpTest {
    @Test
    void echo() throws Exception {
        try (TenonHttpServer server = TenonHttpServer.start(WebSocketHttpTest.class)) {
            String uri = server.baseUri().replaceFirst("^http", "ws") + "/ws";
            WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                    .subprotocols("chat")
                    .buildAsync(URI.create(uri), new WebSocket.Listener() { /* ... */ })
                    .get(10, TimeUnit.SECONDS);
            socket.sendText("hello", true).get(10, TimeUnit.SECONDS);
        }
    }
}
```

单元测试层面，可构造 `EmbeddedChannel`，加入 `HttpServerCodec` + `HttpObjectAggregator`，调用 `WebSocketPipelineCustomizer.customize(...)`，然后向通道写入握手 `FullHttpRequest` 与 `TextWebSocketFrame`。
