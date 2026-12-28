# 可插拔服务端 SPI

Tenon 将容器无关的 MVC 核心与 HTTP 传输层分离。`tenon-web` 负责路由、依赖绑定、序列化、校验以及请求/响应抽象；`tenon-server` 定义 `Server` / `ServerProvider` SPI，并提供共享的 `AbstractServer` 生命周期与 `RequestDispatcher` 管线。各 provider 模块把具体 HTTP 容器适配到 `HttpExchange`，并通过 `ServiceLoader<ServerProvider>` 自动注册。

## Provider 列表

| 模块 | provider 名称 | 容器 | 说明 |
| --- | --- | --- | --- |
| `tenon-server-undertow` | `undertow` | Undertow 2.4 core / 2.3 servlet（XNIO） | 示例默认；BlockingHandler + XNIO worker 线程 |
| `tenon-server-tomcat` | `tomcat` | 内嵌 Tomcat 11（Jakarta Servlet） | 同步 Servlet 桥接到共享 dispatcher |

## 切换服务器

在工程中**只引入一个** provider 依赖即可，无需额外配置：`ServerFactory` 会自动发现 classpath 上唯一的 `ServerProvider`：

```xml
<!-- Undertow（默认） -->
<dependency>
  <groupId>org.tenonframework</groupId>
  <artifactId>tenon-server-undertow</artifactId>
</dependency>
```

把该依赖替换为 `tenon-server-tomcat` 即完成切换，控制器、过滤器、拦截器和业务配置均无需改动。

当 classpath 上同时存在两个 provider（例如测试或迁移阶段），默认使用 `undertow`。若需在嵌入式或测试代码中指定其他 provider，可通过 `ServerOptions.builder().serverName("tomcat")` 传给 `ServerFactory.create(...)`（测试也可用 `TenonHttpServer.startWithProvider(...)`）。不再提供 `app.server` 配置项。

## Provider 专属配置

容器调优参数位于顶层的 `server` 节点，仅当前启用的 provider 节会生效；键名同时支持 kebab-case 与 camelCase。

```yaml
server:
  undertow:
    io-threads: 11         # XNIO IO 线程；默认 max(2, CPU 核数)
    worker-threads: 200    # XNIO worker 线程；默认 max(4, CPU 核数 * 2)
    buffer-size: 16KB      # 缓冲区大小，支持字节数或 B/KB/MB；默认 16KB
  tomcat:
    max-threads: 200       # 默认 max(4, CPU 核数 * 2)
    min-spare-threads: 4   # 默认 min(4, max(2, maxThreads))
    connection-timeout: 20000
    keep-alive-timeout: 30000
    processor-cache: 500
```

| `server.undertow` | 默认值 | 说明 |
| --- | --- | --- |
| `io-threads` | `max(2, CPU 核数)` | XNIO IO 线程数 |
| `worker-threads` | `max(4, CPU 核数 * 2)` | XNIO worker 线程数（执行请求） |
| `buffer-size` | `16KB` | 缓冲区大小，支持字节数或 `B`/`KB`/`MB` 后缀 |

| `server.tomcat` | 默认值 | 说明 |
| --- | --- | --- |
| `max-threads` | `max(4, CPU 核数 * 2)` | Connector 最大工作线程数 |
| `min-spare-threads` | `min(4, max(2, maxThreads))` | Connector 最小空闲线程数 |
| `connection-timeout` | `20000` | 连接超时（毫秒） |
| `keep-alive-timeout` | `30000` | Keep-alive 超时（毫秒） |
| `processor-cache` | `500` | 请求处理器缓存数量 |

未配置的参数回退到上述容器默认值。配置文件中已声明的标量键支持通过点分路径外部覆盖，例如 `-Dserver.undertow.io-threads=8`、`SERVER_TOMCAT_MAX_THREADS=100`。

## 一致的行为

所有 provider 共用同一个 `RequestDispatcher`，因此 MVC 行为保持一致：

* JAX-RS 风格路由、路径/查询/请求头/Cookie 绑定、`Context` / `Request` / `Response` 身份与 `ThreadValue` 作用域；
* `RequestFilter` 短路、`InterceptorChain`、`ArgumentResolver`、参数校验与序列化；
* multipart 上传、`RawBody` 下载与 `StreamBody` 流式响应；
* 请求直接在容器工作线程执行；并发、连接上限与 accept 队列由容器自身管理；
* 优雅停机：停止接入 → 等待在途请求写回响应 → 释放容器资源并关闭 `AppContext`。

嵌入式或测试场景可直接调用 `ServerFactory.create(ServerOptions).start()`，返回提供 `name()`、`boundPort()`、`startAsync()`、`stop()` 的 `Server` 句柄。`examples/example-test-case` 中的 `ServerProviderSwitchTest` 对两个 provider 逐一验证了同一套 MVC 契约。

## WebSocket

`tenon-server-websocket` 基于标准 Jakarta WebSocket 2.2（`jakarta.websocket.*`）构建，在 Tenon 内部仅依赖 `tenon-core`。WebSocket 通过 `ServerExtension` SPI 按需加载：只需额外引入与当前 provider 对应的扩展模块，`tenon-server-undertow` 与 `tenon-server-tomcat` 本身不引入任何 WebSocket 实现依赖。

| Provider | 需额外引入的依赖 | JSR-356 运行时 |
| --- | --- | --- |
| Undertow | `org.tenonframework:tenon-server-undertow-websocket` | `undertow-websockets-jsr` |
| Tomcat | `org.tenonframework:tenon-server-tomcat-websocket` | `tomcat-embed-websocket` |

应用扫描包下的 `@ServerEndpoint` 类会自动注册，同一份端点代码可在两个容器间无缝切换。

```java
@ServerEndpoint("/ws/echo")
public class EchoEndpoint {
    @OnOpen
    public void onOpen(Session session) {
        WebSocketSessionRegistry.global().register(session);
    }

    @OnMessage
    public void onMessage(Session session, String text) {
        session.getAsyncRemote().sendText("echo:" + text);
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        WebSocketSessionRegistry.global().unregister(session.getId());
    }
}
```

```yaml
web:
  websocket:
    enabled: true
    max-text-message-buffer-size: 8192
    max-binary-message-buffer-size: 8192
    max-session-idle-timeout: 60000
    async-send-timeout: 5000
```

`WebSocketSessionRegistry.global()` 提供 `broadcastText` / `broadcastBinary`，服务停机时会自动关闭所有已注册会话。HTTP Upgrade 请求在进入 `RequestDispatcher` 之前被拦截，普通 HTTP 路由不受影响。`RequestFilter` 与 `Interceptor` 链仅作用于 HTTP 请求，握手鉴权请在 `@OnOpen` 或 `ServerEndpointConfig.Configurator` 中完成。

`examples/example-test-case` 中的 `JakartaWebSocketTest` 对 Undertow 与 Tomcat 逐一验证了同一套 echo 端点。
