package com.example.websocket.endpoint;

import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.websocket.WebSocketSessionRegistry;

/**
 * Broadcast chat endpoint on {@code /ws/chat}.
 *
 * <p>Per-connection state lives in {@link Session#getUserProperties()} because the container
 * creates one endpoint instance per connection (or reuses a shared instance depending on the
 * provider); keeping mutable connection state in fields would not be portable.</p>
 *
 * @author Tang
 */
@ServerEndpoint("/ws/chat")
public final class ChatEndpoint {

    /** Handshake path of this endpoint. */
    public static final String PATH = "/ws/chat";

    private static final Log LOG = LogFactory.getLog(ChatEndpoint.class);
    private static final String NAME_KEY = "name";

    /**
     * Registers the session, assigns a default nickname and announces the join.
     * @param session the WebSocket session
     */
    @OnOpen
    public void onOpen(Session session) {
        WebSocketSessionRegistry registry = WebSocketSessionRegistry.global();
        registry.register(session);
        session.getUserProperties().put(NAME_KEY, "guest-" + shortId(session));
        send(session, "welcome:" + session.getId());
        registry.broadcastText(PATH, "join:" + nickname(session));
    }

    /**
     * Handles chat commands and broadcasts normal messages to everyone in {@code /ws/chat}.
     * @param session the WebSocket session
     * @param text the received text
     */
    @OnMessage
    public void onMessage(Session session, String text) {
        WebSocketSessionRegistry registry = WebSocketSessionRegistry.global();
        if (text.startsWith("/name ")) {
            String name = text.substring("/name ".length()).trim();
            if (!name.isEmpty()) {
                session.getUserProperties().put(NAME_KEY, name);
                send(session, "nickname:" + name);
            }
            return;
        }
        if ("/count".equals(text)) {
            send(session, "online:" + registry.sessions(PATH).size());
            return;
        }
        registry.broadcastText(PATH, "chat:" + nickname(session) + ":" + text);
    }

    /**
     * Announces the leave and unregisters the session.
     * @param session the WebSocket session
     * @param reason the close reason
     */
    @OnClose
    public void onClose(Session session, CloseReason reason) {
        WebSocketSessionRegistry registry = WebSocketSessionRegistry.global();
        registry.broadcastText(PATH, "leave:" + nickname(session));
        registry.unregister(session.getId());
        LOG.info("Chat session closed: " + session.getId() + " status="
                + (reason == null ? "unknown" : reason.getCloseCode().getCode()));
    }

    /**
     * Logs endpoint errors.
     * @param session the WebSocket session
     * @param cause the failure
     */
    @OnError
    public void onError(Session session, Throwable cause) {
        LOG.warn("Chat session error: " + (session == null ? "handshake" : session.getId()), cause);
    }

    private static void send(Session session, String text) {
        session.getAsyncRemote().sendText(text);
    }

    private static String nickname(Session session) {
        Object name = session.getUserProperties().get(NAME_KEY);
        return name == null ? "guest-" + shortId(session) : String.valueOf(name);
    }

    private static String shortId(Session session) {
        String id = session.getId();
        return id.length() <= 8 ? id : id.substring(id.length() - 8);
    }
}
