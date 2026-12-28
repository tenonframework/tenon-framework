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

import java.nio.ByteBuffer;

/**
 * Standard JSR-356 echo endpoint on {@code /ws/echo}.
 *
 * <p>Endpoints are instantiated by the Jakarta WebSocket container (Undertow or Tomcat),
 * not by Guice, so shared state such as the session registry is accessed through
 * {@link WebSocketSessionRegistry#global()}.</p>
 *
 * @author Tang
 */
@ServerEndpoint("/ws/echo")
public final class EchoEndpoint {

    /** Handshake path of this endpoint. */
    public static final String PATH = "/ws/echo";

    private static final Log LOG = LogFactory.getLog(EchoEndpoint.class);

    /**
     * Registers the session so HTTP routes and shutdown hooks can observe it.
     * @param session the WebSocket session
     */
    @OnOpen
    public void onOpen(Session session) {
        WebSocketSessionRegistry.global().register(session);
        session.getAsyncRemote().sendText("echo-ready:" + session.getId());
    }

    /**
     * Echoes text frames back with an {@code echo:} prefix.
     * @param session the WebSocket session
     * @param message the received text
     */
    @OnMessage
    public void onMessage(Session session, String message) {
        session.getAsyncRemote().sendText("echo:" + message);
    }

    /**
     * Echoes binary frames back to the sender using a defensive copy of the buffer.
     * @param session the WebSocket session
     * @param bytes the received binary payload
     */
    @OnMessage
    public void onBinaryMessage(Session session, ByteBuffer bytes) {
        session.getAsyncRemote().sendBinary(bytes.asReadOnlyBuffer());
    }

    /**
     * Unregisters the session on close.
     * @param session the WebSocket session
     * @param reason the close reason
     */
    @OnClose
    public void onClose(Session session, CloseReason reason) {
        WebSocketSessionRegistry.global().unregister(session.getId());
    }

    /**
     * Logs endpoint errors.
     * @param session the WebSocket session
     * @param cause the failure
     */
    @OnError
    public void onError(Session session, Throwable cause) {
        LOG.warn("Echo session error: " + (session == null ? "handshake" : session.getId()), cause);
    }
}
