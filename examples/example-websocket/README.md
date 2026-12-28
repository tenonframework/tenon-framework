# example-websocket

A runnable Jakarta WebSocket (JSR-356) example for Tenon. It demonstrates standard
`@ServerEndpoint` discovery, echo and broadcast chat, session registration shared with an MVC
route, and a browser client served by `tenon-web-static` — all on the same HTTP port as
Undertow or Tomcat.

## Requirements

- Java 17+ at runtime (compiled with `--release 17`); Java 25 additionally enables virtual
  threads and the `ThreadValue` `ScopedValue` backend.
- Maven 3.8+ to build.

## Layout

```text
src/main/java/com/example/websocket/
  Main.java                               App.start(Main.class, args)
  controller/StatusController.java        MVC route GET /api/status
  endpoint/EchoEndpoint.java              @ServerEndpoint("/ws/echo")
  endpoint/ChatEndpoint.java              @ServerEndpoint("/ws/chat") with broadcast
src/main/resources/
  config.yml                              web.websocket + web.static
  static/index.html                       browser client
```

## Run

From the repository root (default provider: Undertow):

```bash
mvn clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
# Optional: override the port
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar --app.port=9090
```

Switch to Tomcat with a Maven profile — only the Tomcat provider and its WebSocket extension
are placed on the classpath:

```bash
mvn -Ptomcat clean package
java -jar examples/example-websocket/target/example-websocket-1.0.0-SNAPSHOT-all.jar
```

Or run `com.example.websocket.Main` directly from an IDE with the desired provider dependency.
The `*-all.jar` is produced by `maven-shade-plugin` with `ServicesResourceTransformer` so the
`TenonModuleProvider` and `ServerExtension` SPI descriptors are merged rather than overwritten.

## Try it

Open <http://localhost:8085/index.html> in two browser tabs, select `/ws/chat`, click
**Connect**, and send messages.

```text
GET  http://localhost:8085/index.html     browser client (tenon-web-static)
GET  http://localhost:8085/api/status     MVC route returning session counts
WS   ws://localhost:8085/ws/chat          chat + broadcast
WS   ws://localhost:8085/ws/echo          text -> "echo:<text>", binary echo
```

Chat text commands:

| Command | Behavior |
| --- | --- |
| `/name Alice` | Set the nickname stored in `session.getUserProperties()` |
| `/count` | Reply with `online:<n>` for `/ws/chat` |
| any other text | Broadcast `chat:<nickname>:<text>` to all `/ws/chat` sessions |

On connect and disconnect, the endpoint broadcasts `join:<nickname>` and `leave:<nickname>`.

## Key implementation notes

- WebSocket support is opt-in per provider: `tenon-server-undertow-websocket` or
  `tenon-server-tomcat-websocket` brings in `tenon-server-websocket` and the container's JSR-356
  implementation, activated through `META-INF/services/org.tenonframework.server.ServerExtension`.
- `App.start()` scans the main class's package for `@ServerEndpoint` classes reflectively, so
  `tenon-app` has no compile-time dependency on the WebSocket API and applications only need
  the standard Jakarta annotation.
- JSR-356 endpoints are instantiated by the container, not Guice. Use
  `WebSocketSessionRegistry.global()` to share sessions with HTTP controllers and shutdown hooks;
  keep per-connection state in `session.getUserProperties()`.
- `web.websocket` settings (`enabled`, buffer sizes, idle timeout, async send timeout) are read
  from the shared startup configuration root and applied to the container's `ServerContainer`.
- Upgrade requests are routed before the MVC dispatcher (Undertow) or by Tomcat's `WsSci`, so
  ordinary HTTP throughput stays unaffected. On shutdown, open sessions are closed with 1001.
- `web.static` maps `classpath:/static/**` to `/**`; there is no directory index for `/`, so
  open `/index.html` explicitly.

## Related docs

- [Server providers](../../docs/guide/web/server.md)
- [Configuration reference](../../docs/reference/config.md)
