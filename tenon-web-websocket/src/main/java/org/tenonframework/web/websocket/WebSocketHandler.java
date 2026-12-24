package org.tenonframework.web.websocket;

import org.tenonframework.web.route.PathMatcher;

/**
 * Endpoint for WebSocket lifecycle and message callbacks.
 *
 * <p>Declare implementations as {@code @Component} classes (found by component scanning) or
 * as {@code @Bean} factory methods; all beans assignable to this type are discovered when the
 * application starts. {@link #getPath()} optionally restricts an endpoint to an Ant-style path
 * pattern, for example {@code /ws/chat}. Enable {@code check-starts-with} when multiple paths
 * share one configured handshake prefix.</p>
 *
 * <p>Callbacks run on the business executor by default (see
 * {@code web.websocket.dispatch-to-business-pool}) inside a {@code ThreadValue} scope, so they
 * never block the Netty event loop. Implementations must still be thread safe because a single
 * instance serves every connection.</p>
 *
 * @author Tang
 */
public interface WebSocketHandler {

    /**
     * Returns the Ant-style path pattern this endpoint handles, or {@code null}/empty for all
     * handshake paths.
     * @return the path pattern
     */
    default String getPath() {
        return null;
    }

    /**
     * Returns whether this endpoint handles the given session.
     * @param session the session
     * @return the result
     */
    default boolean matches(WebSocketSession session) {
        String pattern = getPath();
        return session != null
                && (pattern == null || pattern.isEmpty()
                || PathMatcher.antMatch(pattern, session.getPath()));
    }

    /**
     * Invoked after a successful handshake.
     * @param session the session
     */
    default void onOpen(WebSocketSession session) {
    }

    /**
     * Invoked for every inbound frame, including close frames.
     * @param session the session
     * @param message the frame snapshot
     */
    default void onMessage(WebSocketSession session, WebSocketMessage message) {
    }

    /**
     * Invoked when the connection becomes inactive.
     * @param session the session
     * @param statusCode the close status code, or {@code 1000} when not reported
     * @param reason the close reason, never {@code null}
     */
    default void onClose(WebSocketSession session, int statusCode, String reason) {
    }

    /**
     * Invoked when the channel reports an exception.
     * @param session the session, or {@code null} when the handshake never completed
     * @param cause the cause
     */
    default void onError(WebSocketSession session, Throwable cause) {
    }
}
