# WebSocket

`tenon-web-websocket` adds WebSocket endpoints to the same Netty port used by the MVC layer. It self-registers through the `TenonModuleProvider` SPI (order 55) and contributes a `ChannelPipelineCustomizer` that installs the protocol and frame handlers **before** `HttpHandler`, so ordinary HTTP requests still reach controllers unchanged.

## Enable

Add the dependency; no configuration class is required. A `/ws` endpoint is available with default settings.

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-web-websocket</artifactId>
</dependency>
```

::: tip Runnable example
`examples/example-websocket` is a complete application: a chat endpoint with broadcasting, a `@Bean`-registered echo endpoint, a browser client at `/index.html` and an MVC `/api/status` route on the same port. See [Example projects](/guide/examples).
:::

## YAML configuration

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

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | When false, no handler is added to the pipeline |
| `path` | `/ws` | Handshake path |
| `subprotocols` | empty | Advertised `Sec-WebSocket-Protocol` values, comma-separated or a YAML list |
| `max-frame-size` | `65536` | Maximum payload length of one frame in bytes |
| `handshake-timeout-millis` | `10000` | Handshake timeout |
| `idle-timeout-seconds` | `0` | Read-idle timeout in seconds; `0` disables idle detection |
| `allowed-origins` | empty (any) | Handshake origin whitelist |
| `check-starts-with` | `false` | Match the handshake path by prefix, enabling `/ws/chat`, `/ws/system`, ... |
| `drop-pong-frames` | `true` | Let Netty consume inbound pong frames |
| `handle-close-frames` | `false` | Let Netty consume close frames instead of delivering them to endpoints |
| `dispatch-to-business-pool` | `true` | Run endpoint callbacks on the business executor instead of the event loop |

Both kebab-case and camelCase keys are accepted, and every scalar leaf can be overridden by environment variables, CLI arguments or `@TenonTest(properties = ...)` using the dotted path (see [Configuration](/guide/configuration)).

`check-starts-with: true` is required when endpoints use different paths under one configured prefix. Endpoint paths themselves are matched with `PathMatcher.antMatch`, so `/ws/**`, `/ws/chat/*` and exact paths all work.

## Endpoints

Implement `WebSocketHandler` and declare it as a `@Component` (found by component scanning) or as a `@Bean` factory method:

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
        // Release per-connection resources here.
    }

    @Override
    public void onError(WebSocketSession session, Throwable cause) {
        // session may be null when the handshake never completed.
    }
}
```

| Callback | When |
| --- | --- |
| `onOpen` | After a successful handshake |
| `onMessage` | For every inbound frame, including close frames |
| `onClose` | When the channel becomes inactive, with the close status and reason |
| `onError` | When the channel reports an exception |

`getPath()` returning `null` (the default) registers the endpoint for every handshake path. An exception thrown by one endpoint is logged and routed to its `onError` without breaking the channel or the other endpoints.

## Session API

`WebSocketSession` wraps the Netty channel; all writes are thread safe.

| API | Description |
| --- | --- |
| `getId()` / `getChannel()` | Stable session id and underlying channel |
| `getUri()` / `getPath()` / `getSubprotocol()` | Handshake URI (with query), path (without query), negotiated subprotocol |
| `getHeaders()` / `getHeader(name)` | Case-insensitive, unmodifiable handshake headers |
| `isOpen()` / `getRemoteAddress()` | Connection state and peer address |
| `getAttributes()` / `getAttribute(k)` / `setAttribute(k, v)` | Thread-safe per-session attribute map |
| `send(String)` / `send(byte[])` | Send text or binary frames |
| `ping()` / `pong()` | Send control frames |
| `close()` / `close(status, reason)` | Send a close frame and shut the channel down |

`WebSocketMessage` is an immutable frame snapshot with `getType()` (`TEXT`, `BINARY`, `PING`, `PONG`, `CLOSE`), `getText()`, `getBytes()` (defensive copy), `getStatusCode()` and `getReason()`.

## Broadcasting

`WebSocketSessionRegistry` is bound as a singleton, so endpoints can inject it directly:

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

| API | Description |
| --- | --- |
| `register` / `unregister` / `find` / `size` | Registry maintenance (called by the framework) |
| `sessions()` / `sessions(pattern)` | Snapshots, optionally filtered by an Ant path pattern |
| `broadcast(text)` / `broadcast(bytes)` | Send to all open sessions |
| `broadcast(pattern, text)` / `broadcast(pattern, bytes)` | Send to sessions whose path matches |
| `sendTo(id, text)` | Send to one session |
| `closeAll()` / `closeAll(status, reason)` | Close and unregister every session |

## @Bean configuration (takes priority)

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

An explicit `WebSocketConfiguration` bean wins over `web.websocket` in `config.yml`. The session registry is always injected; endpoints and the configuration are discovered from the container.

## Execution model

With `dispatch-to-business-pool: true` (the default), `onOpen` / `onMessage` / `onClose` / `onError` run on the same business executor as controller calls, each wrapped in a `ThreadValue.scope().run(...)` (see [Scoped values](/guide/thread-value)). They never block the Netty event loop. Endpoint instances are shared across all connections and must be thread safe.

Set `dispatch-to-business-pool: false` only for embedded-channel tests; callbacks then run on the event loop and must never block.

## Common pitfalls

| Pitfall | Guidance |
| --- | --- |
| Prefer `handle-close-frames: false` | The default lets the framework answer close frames and deliver their status/reason to `onClose`. Enabling Netty's handler consumes close frames, so `onMessage` never sees `CLOSE` and `onClose` reports `1000`. |
| Peers that never send data | `idle-timeout-seconds` counts read-idle time; use client pings or disable it. |
| Subprotocol mismatch | `subprotocols` must contain the value requested by the client, otherwise no protocol is negotiated (`getSubprotocol()` returns `null`). |
| Large messages | `max-frame-size` caps a single frame; larger payloads fail the connection. |
| Path routing | With `check-starts-with: false` only the exact configured `path` handshakes, even if endpoints declare other paths. |
| Authentication | Shiro's interceptor wraps MVC routes, not WebSocket frames. Authenticate inside `onOpen` (for example from handshake headers) instead. |
| Origin checks | `allowed-origins` is a handshake-time whitelist; an empty list accepts every origin. |

## Testing

`TenonHttpServer` starts a real server on a random port, so the JDK `HttpClient` WebSocket client can be used directly:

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

For unit-level tests, build an `EmbeddedChannel` with `HttpServerCodec` + `HttpObjectAggregator`, call `WebSocketPipelineCustomizer.customize(...)`, then write a handshake `FullHttpRequest` and `TextWebSocketFrame`s into the channel.
