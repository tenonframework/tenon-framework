package com.example.websocket;

import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import org.tenonframework.server.websocket.WebSocketSessionRegistry;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standard JSR-356 echo endpoint used to verify both container providers.
 *
 * @author Tang
 */
@ServerEndpoint("/ws/echo")
public final class EchoWebSocketEndpoint {

    /** Number of completed close callbacks. */
    public static final AtomicInteger CLOSES = new AtomicInteger();

    /**
     * Registers the session on open.
     * @param session the WebSocket session
     */
    @OnOpen
    public void onOpen(Session session) {
        WebSocketSessionRegistry.global().register(session);
    }

    /**
     * Echoes the received text back to the sender.
     * @param session the WebSocket session
     * @param message the received text
     */
    @OnMessage
    public void onMessage(Session session, String message) {
        session.getAsyncRemote().sendText("echo:" + message);
    }

    /**
     * Unregisters the session on close.
     * @param session the WebSocket session
     * @param reason the close reason
     */
    @OnClose
    public void onClose(Session session, CloseReason reason) {
        WebSocketSessionRegistry.global().unregister(session.getId());
        CLOSES.incrementAndGet();
    }
}
