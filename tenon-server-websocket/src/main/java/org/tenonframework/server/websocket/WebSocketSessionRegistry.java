package org.tenonframework.server.websocket;

import jakarta.websocket.CloseReason;
import jakarta.websocket.Session;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe registry of open JSR-356 {@link Session} instances with broadcast helpers.
 *
 * <p>A process-wide default instance is available via {@link #global()} for endpoints and
 * shutdown hooks; applications may also create isolated registries.</p>
 *
 * @author Tang
 */
public final class WebSocketSessionRegistry {

    private static final Log LOG = LogFactory.getLog(WebSocketSessionRegistry.class);
    private static final WebSocketSessionRegistry GLOBAL = new WebSocketSessionRegistry();

    private final ConcurrentMap<String, Session> sessions = new ConcurrentHashMap<>();

    /** Creates an empty registry. */
    public WebSocketSessionRegistry() {
    }

    /** @return the process-wide default registry */
    public static WebSocketSessionRegistry global() {
        return GLOBAL;
    }

    /**
     * Registers a session by its JSR-356 id.
     * @param session the session
     */
    public void register(Session session) {
        if (session != null) {
            sessions.put(session.getId(), session);
        }
    }

    /**
     * Removes a session by id.
     * @param id the session id
     * @return the removed session, or {@code null}
     */
    public Session unregister(String id) {
        return id == null ? null : sessions.remove(id);
    }

    /**
     * Finds a session by id.
     * @param id the session id
     * @return the session, or {@code null}
     */
    public Session find(String id) {
        return id == null ? null : sessions.get(id);
    }

    /** @return the number of registered sessions */
    public int size() {
        return sessions.size();
    }

    /** @return an immutable snapshot of all registered sessions */
    public List<Session> sessions() {
        return Collections.unmodifiableList(new ArrayList<>(sessions.values()));
    }

    /**
     * Returns sessions whose request URI path matches an endpoint path template.
     * @param pathPattern the template, for example {@code /ws/chat} or {@code /ws/{id}}
     * @return the matching sessions
     */
    public List<Session> sessions(String pathPattern) {
        java.util.regex.Pattern pattern = WebSocketEndpointRegistry.pathPattern(pathPattern);
        if (pattern == null) {
            return Collections.emptyList();
        }
        List<Session> result = new ArrayList<>();
        for (Session session : sessions.values()) {
            if (pattern.matcher(pathOf(session)).matches()) {
                result.add(session);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Broadcasts a text message to all open sessions using asynchronous sends.
     * @param text the message
     * @return the number of sessions written to
     */
    public int broadcastText(String text) {
        return broadcast(sessions(), text);
    }

    /**
     * Broadcasts a text message to sessions matching a path template.
     * @param pathPattern the endpoint path template
     * @param text the message
     * @return the number of sessions written to
     */
    public int broadcastText(String pathPattern, String text) {
        return broadcast(sessions(pathPattern), text);
    }

    /**
     * Broadcasts a binary message to all open sessions using asynchronous sends.
     * @param bytes the message
     * @return the number of sessions written to
     */
    public int broadcastBinary(byte[] bytes) {
        return broadcast(sessions(), bytes);
    }

    /**
     * Closes all registered sessions with the given status code and reason.
     * @param code the close status code
     * @param reason the close reason
     * @return the number of sessions closed
     */
    public int closeAll(int code, String reason) {
        int count = 0;
        for (Session session : sessions.values()) {
            if (session.isOpen()) {
                try {
                    session.close(new CloseReason(
                            CloseReason.CloseCodes.getCloseCode(code), reason));
                    count++;
                } catch (IOException | IllegalStateException e) {
                    LOG.debug("Failed to close WebSocket session " + session.getId() + ": "
                            + e.getMessage());
                }
            }
            sessions.remove(session.getId());
        }
        return count;
    }

    private int broadcast(Collection<Session> targets, String text) {
        int count = 0;
        for (Session session : targets) {
            if (session.isOpen()) {
                try {
                    session.getAsyncRemote().sendText(text);
                    count++;
                } catch (IllegalStateException e) {
                    LOG.debug("Failed to broadcast text to session " + session.getId() + ": "
                            + e.getMessage());
                }
            }
        }
        return count;
    }

    private int broadcast(Collection<Session> targets, byte[] bytes) {
        int count = 0;
        for (Session session : targets) {
            if (session.isOpen()) {
                try {
                    session.getAsyncRemote().sendBinary(java.nio.ByteBuffer.wrap(bytes));
                    count++;
                } catch (IllegalStateException e) {
                    LOG.debug("Failed to broadcast binary to session " + session.getId() + ": "
                            + e.getMessage());
                }
            }
        }
        return count;
    }

    private static String pathOf(Session session) {
        String uri = session.getRequestURI() == null ? "/" : session.getRequestURI().getPath();
        if (uri == null || uri.isEmpty()) {
            return "/";
        }
        return uri;
    }
}
