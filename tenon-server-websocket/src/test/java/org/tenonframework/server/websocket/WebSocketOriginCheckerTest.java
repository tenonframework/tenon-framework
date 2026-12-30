package org.tenonframework.server.websocket;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for WebSocket origin validation.
 *
 * @author Tang
 */
class WebSocketOriginCheckerTest {

    @Test
    void sameOriginPolicyRejectsCrossSiteOrigin() {
        assertFalse(WebSocketOriginChecker.isAllowed(
                "https://evil.example", "app.example.com:8443", "https", List.of()));
        assertTrue(WebSocketOriginChecker.isAllowed(
                "https://app.example.com:8443", "app.example.com:8443", "https", List.of()));
        assertTrue(WebSocketOriginChecker.isAllowed(
                "http://app.example.com", "app.example.com:80", "http", List.of()));
        assertTrue(WebSocketOriginChecker.isAllowed(
                null, "app.example.com", "https", List.of()));
    }

    @Test
    void whitelistAllowsConfiguredOriginsOnly() {
        List<String> allowed = List.of("https://app.example.com", "https://*.trusted.example");
        assertTrue(WebSocketOriginChecker.isAllowed(
                "https://app.example.com", "ws.example.com", "https", allowed));
        assertTrue(WebSocketOriginChecker.isAllowed(
                "https://cdn.trusted.example", "ws.example.com", "https", allowed));
        assertFalse(WebSocketOriginChecker.isAllowed(
                "https://evil.example", "ws.example.com", "https", allowed));
        assertFalse(WebSocketOriginChecker.isAllowed(
                "https://trusted.example", "ws.example.com", "https", allowed));
    }

    @Test
    void loadsAllowedOriginsFromConfiguration() {
        WebSocketConfig config = WebSocketConfig.load(Map.of("web", Map.of("websocket", Map.of(
                "allowed-origins", List.of("https://app.example.com")))));
        assertEquals(List.of("https://app.example.com"), config.getAllowedOrigins());
    }

    @Test
    void detectsWebSocketUpgrade() {
        assertTrue(WebSocketOriginChecker.isWebSocketUpgrade("websocket", "keep-alive, Upgrade"));
        assertFalse(WebSocketOriginChecker.isWebSocketUpgrade("h2c", "Upgrade"));
    }
}
