package com.example.websocket.endpoint;

import com.google.inject.Inject;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.websocket.WebSocketHandler;
import org.tenonframework.web.websocket.WebSocketMessage;
import org.tenonframework.web.websocket.WebSocketSession;
import org.tenonframework.web.websocket.WebSocketSessionRegistry;

/**
 * Chat endpoint discovered by component scanning and restricted to {@code /ws/chat}.
 *
 * <p>Demonstrates path routing, per-session attributes, the injected
 * {@link WebSocketSessionRegistry} for broadcasting, text/binary/control frames and the
 * full lifecycle. A single instance serves every connection, so no mutable per-connection
 * state is kept in fields; the nickname lives in the session attribute map instead.</p>
 *
 * @author Tang
 */
@Component
public class ChatEndpoint implements WebSocketHandler {

    /** Handshake path of this endpoint. */
    public static final String PATH = "/ws/chat";

    private static final Log LOG = LogFactory.getLog(ChatEndpoint.class);

    private final WebSocketSessionRegistry registry;

    /**
     * Creates the endpoint with the shared session registry.
     * @param registry the registry
     */
    @Inject
    public ChatEndpoint(WebSocketSessionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String getPath() {
        return PATH;
    }

    @Override
    public void onOpen(WebSocketSession session) {
        session.setAttribute("name", "guest-" + shortId(session));
        session.send("welcome:" + session.getId()
                + " (subprotocol=" + session.getSubprotocol() + ")");
        registry.broadcast(PATH, "join:" + nickname(session));
        LOG.info("Chat session opened: " + session.getId() + " from " + session.getRemoteAddress());
    }

    @Override
    public void onMessage(WebSocketSession session, WebSocketMessage message) {
        if (message.isText()) {
            handleText(session, message.getText());
        } else if (message.isBinary()) {
            // Binary frames are echoed back to the sender as a defensive copy.
            session.send(message.getBytes());
        } else if (message.getType() == WebSocketMessage.Type.PING) {
            session.pong();
        }
        // CLOSE frames are answered by the framework; onClose carries the status and reason.
    }

    @Override
    public void onClose(WebSocketSession session, int statusCode, String reason) {
        LOG.info("Chat session closed: " + session.getId() + " status=" + statusCode
                + " reason=" + reason);
        registry.broadcast(PATH, "leave:" + nickname(session));
    }

    @Override
    public void onError(WebSocketSession session, Throwable cause) {
        LOG.warn("Chat session error: " + (session == null ? "handshake" : session.getId()), cause);
    }

    private void handleText(WebSocketSession session, String text) {
        if (text.startsWith("/name ")) {
            String name = text.substring("/name ".length()).trim();
            if (!name.isEmpty()) {
                session.setAttribute("name", name);
                session.send("nickname:" + name);
            }
            return;
        }
        if ("/count".equals(text)) {
            session.send("online:" + registry.sessions(PATH).size());
            return;
        }
        registry.broadcast(PATH, "chat:" + nickname(session) + ":" + text);
    }

    private static String nickname(WebSocketSession session) {
        String name = session.getAttribute("name");
        return name == null ? "guest-" + shortId(session) : name;
    }

    private static String shortId(WebSocketSession session) {
        String id = session.getId();
        return id.length() <= 8 ? id : id.substring(id.length() - 8);
    }
}
