package org.tenonframework.web.websocket;

import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus;
import org.tenonframework.web.route.PathMatcher;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe registry of established WebSocket sessions with broadcast helpers.
 *
 * <p>A single instance is created by {@link WebSocketPipelineCustomizer} and shared by every
 * channel. Applications can contribute their own instance with a {@code @Bean} of this type,
 * or obtain the default one from the customizer.</p>
 *
 * @author Tang
 */
public final class WebSocketSessionRegistry {

    private final ConcurrentMap<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    /**
     * Creates an empty registry.
     */
    public WebSocketSessionRegistry() {
    }

    /**
     * Adds or replaces a session.
     * @param session the session
     */
    public void register(WebSocketSession session) {
        if (session != null) {
            sessions.put(session.getId(), session);
        }
    }

    /**
     * Removes a session by id.
     * @param id the session id
     * @return the removed session, or {@code null}
     */
    public WebSocketSession unregister(String id) {
        return id == null ? null : sessions.remove(id);
    }

    /**
     * Returns a session by id.
     * @param id the session id
     * @return the session, or {@code null}
     */
    public WebSocketSession find(String id) {
        return id == null ? null : sessions.get(id);
    }

    /**
     * Returns the number of registered sessions.
     * @return the count
     */
    public int size() {
        return sessions.size();
    }

    /**
     * Returns an immutable snapshot of all registered sessions.
     * @return the sessions
     */
    public List<WebSocketSession> sessions() {
        return Collections.unmodifiableList(new ArrayList<>(sessions.values()));
    }

    /**
     * Returns the sessions whose handshake path matches an Ant-style pattern.
     * @param pathPattern the pattern, for example {@code /ws/chat} or {@code /ws/**}
     * @return the matching sessions
     */
    public List<WebSocketSession> sessions(String pathPattern) {
        List<WebSocketSession> result = new ArrayList<>();
        for (WebSocketSession session : sessions.values()) {
            if (pathPattern == null || pathPattern.isEmpty()
                    || PathMatcher.antMatch(pathPattern, session.getPath())) {
                result.add(session);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Sends a text frame to every open session.
     * @param text the text
     * @return the number of sessions written to
     */
    public int broadcast(String text) {
        return broadcast(null, text);
    }

    /**
     * Sends a binary frame to every open session.
     * @param bytes the payload
     * @return the number of sessions written to
     */
    public int broadcast(byte[] bytes) {
        return broadcast(null, bytes);
    }

    /**
     * Sends a text frame to open sessions whose path matches the pattern.
     * @param pathPattern the path pattern, or {@code null} for all sessions
     * @param text the text
     * @return the number of sessions written to
     */
    public int broadcast(String pathPattern, String text) {
        int count = 0;
        for (WebSocketSession session : sessions(pathPattern)) {
            if (session.isOpen()) {
                session.send(text);
                count++;
            }
        }
        return count;
    }

    /**
     * Sends a binary frame to open sessions whose path matches the pattern.
     * @param pathPattern the path pattern, or {@code null} for all sessions
     * @param bytes the payload
     * @return the number of sessions written to
     */
    public int broadcast(String pathPattern, byte[] bytes) {
        int count = 0;
        for (WebSocketSession session : sessions(pathPattern)) {
            if (session.isOpen()) {
                session.send(bytes);
                count++;
            }
        }
        return count;
    }

    /**
     * Sends a text frame to one session.
     * @param id the session id
     * @param text the text
     * @return true when the session exists and is open
     */
    public boolean sendTo(String id, String text) {
        WebSocketSession session = find(id);
        if (session == null || !session.isOpen()) {
            return false;
        }
        session.send(text);
        return true;
    }

    /**
     * Closes and unregisters all sessions.
     * @return the number of sessions closed
     */
    public int closeAll() {
        return closeAll(WebSocketCloseStatus.NORMAL_CLOSURE.code(), "server shutdown");
    }

    /**
     * Closes and unregisters all sessions with an explicit status and reason.
     * @param statusCode the close status code
     * @param reason the close reason
     * @return the number of sessions closed
     */
    public int closeAll(int statusCode, String reason) {
        Collection<WebSocketSession> snapshot = new ArrayList<>(sessions.values());
        for (WebSocketSession session : snapshot) {
            sessions.remove(session.getId(), session);
            if (session.isOpen()) {
                session.close(statusCode, reason);
            }
        }
        return snapshot.size();
    }
}
