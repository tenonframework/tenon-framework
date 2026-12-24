# example-websocket

A runnable WebSocket example for Tenon. It demonstrates WebSocket endpoints and ordinary MVC routes coexisting on the same Netty port, `@Component` and `@Bean` endpoint discovery, session attributes, broadcasting, and a browser client served by `tenon-web-static`.

## Requirements

- Java 17+ at runtime (compiled with `--release 17`); Java 25 additionally enables virtual threads and the `ThreadValue` `ScopedValue` backend.
- Maven 3.8+ to build.

## Layout

```text
src/main/java/com/example/websocket/
  Main.java                               App.start(Main.class, args)
  config/WebSocketBeans.java              @Config + @Bean endpoint registration
  controller/StatusController.java        MVC route GET /api/status
  endpoint/ChatEndpoint.java              @Component endpoint on /ws/chat (broadcast)
  endpoint/EchoEndpoint.java              plain WebSocketHandler on /ws/echo
src/main/resources/
  config.yml                              web.websocket + web.static
  static/index.html                       browser client
```

## Run

From the repository root:

```bash
mvn clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# Optional: override the port
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar --app.port=9090
```

Or run `com.example.websocket.Main` directly from an IDE. The `*-all.jar` is produced by `maven-shade-plugin` with `ServicesResourceTransformer` so the `TenonModuleProvider` SPI descriptors of `tenon-aop`, `tenon-web-static` and `tenon-web-websocket` are merged.

## Try it

Open <http://localhost:8080/index.html> in two browser tabs, select `/ws/chat`, click **Connect**, and send messages. Handshakes use the `chat` subprotocol advertised by `web.websocket.subprotocols`.

```text
GET  http://localhost:8080/index.html     browser client (tenon-web-static)
GET  http://localhost:8080/api/status     MVC route returning session counts
WS   ws://localhost:8080/ws/chat          subprotocol "chat"; chat + broadcast
WS   ws://localhost:8080/ws/echo          text -> "echo:<text>", binary echo, ping -> pong
```

Chat text commands:

| Command | Behavior |
| --- | --- |
| `/name Alice` | Set the nickname stored in `session.getAttributes()` |
| `/count` | Reply with `online:<n>` for `/ws/chat` |
| any other text | Broadcast `chat:<nickname>:<text>` to all `/ws/chat` sessions |

On connect and disconnect, the endpoint broadcasts `join:<nickname>` and `leave:<nickname>`. Binary frames are echoed back to the sender; inbound ping frames are answered with a pong.

## Key implementation notes

- `web.websocket.check-starts-with: true` lets `/ws/chat` and `/ws/echo` share the single `/ws` handshake prefix. `getPath()` on each endpoint is matched with `PathMatcher.antMatch`.
- The framework discovers every container bean assignable to `WebSocketHandler`, so `ChatEndpoint` (`@Component`) and `EchoEndpoint` (returned from `@Bean`) are both active.
- `WebSocketSessionRegistry` is a singleton; inject it to broadcast or inspect sessions. `StatusController` reads the same registry over HTTP.
- `web.websocket.handle-close-frames: false` (default) lets the framework answer close frames while passing the real status and reason to `onClose`.
- Callbacks run on the business executor inside a `ThreadValue.scope().run(...)` (`dispatch-to-business-pool: true`), so they do not block the Netty event loop. Endpoint instances are shared across all connections and must be thread safe.
- `web.static` maps `classpath:/static/**` to `/**`; there is no directory index for `/`, so open `/index.html` explicitly.

## Related docs

- [WebSocket](../../docs/guide/extensions/websocket.md)
- [Example projects](../../docs/guide/examples.md)
- [Static resources](../../docs/guide/extensions/static.md)
