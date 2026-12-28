package org.tenonframework.server.websocket;

import jakarta.websocket.RemoteEndpoint;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the container-neutral Jakarta WebSocket specification helpers.
 *
 * @author Tang
 */
class WebSocketSpecTest {

    @ServerEndpoint("/ws/echo")
    static final class EchoEndpoint {
    }

    @ServerEndpoint("/ws/{room}/chat")
    static final class RoomEndpoint {
    }

    @Test
    void configReadsWebWebSocketSection() {
        WebSocketConfig config = WebSocketConfig.load(Map.of(
                "web", Map.of("websocket", Map.of(
                        "enabled", "false",
                        "max-text-message-buffer-size", "16384",
                        "max-binary-message-buffer-size", "32768",
                        "max-session-idle-timeout", "60000",
                        "async-send-timeout", "5000"))));
        assertFalse(config.isEnabled());
        assertEquals(16384, config.getMaxTextMessageBufferSize());
        assertEquals(32768, config.getMaxBinaryMessageBufferSize());
        assertEquals(60000L, config.getMaxSessionIdleTimeout());
        assertEquals(5000L, config.getAsyncSendTimeout());
        assertTrue(WebSocketConfig.load(Map.of()).isEnabled());
    }

    @Test
    void endpointDiscoveryAndUpgradeDetection() {
        List<Class<?>> endpoints = WebSocketEndpointRegistry.annotatedEndpoints(
                List.of(EchoEndpoint.class, RoomEndpoint.class, String.class));
        assertEquals(2, endpoints.size());
        assertEquals("/ws/echo", WebSocketEndpointRegistry.pathOf(EchoEndpoint.class));

        assertTrue(WebSocketEndpointRegistry.isUpgrade(
                "/ws/echo", "websocket", "keep-alive, Upgrade", endpoints));
        assertTrue(WebSocketEndpointRegistry.isUpgrade(
                "/ws/42/chat", "WebSocket", "upgrade", endpoints));
        assertFalse(WebSocketEndpointRegistry.isUpgrade(
                "/ws/unknown", "websocket", "Upgrade", endpoints));
        assertFalse(WebSocketEndpointRegistry.isUpgrade(
                "/ws/echo", "h2c", "Upgrade", endpoints));
        assertFalse(WebSocketEndpointRegistry.isUpgrade(
                "/ws/echo", "websocket", "keep-alive", endpoints));
        assertFalse(WebSocketEndpointRegistry.isUpgrade("/ws/echo", "websocket", "Upgrade", null));
    }

    @Test
    void sessionRegistryTracksAndBroadcasts() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        List<String> sent = new ArrayList<>();
        List<String> closed = new ArrayList<>();
        Session first = mockSession("s1", "/ws/echo", sent, closed);
        Session second = mockSession("s2", "/ws/42/chat", sent, closed);
        registry.register(first);
        registry.register(second);
        assertEquals(2, registry.size());
        assertEquals(first, registry.find("s1"));
        assertEquals(1, registry.sessions("/ws/{id}").size());
        assertEquals(1, registry.broadcastText("/ws/{id}", "hi"));
        assertEquals(List.of("hi"), sent);
        assertEquals(2, registry.broadcastText("all"));
        assertTrue(sent.contains("all"));
        assertEquals(2, registry.closeAll(1001, "shutdown"));
        assertEquals(2, closed.size());
        assertEquals(0, registry.size());
        assertEquals(0, registry.broadcastText("none"));
    }

    private static Session mockSession(String id, String path, List<String> sent,
                                       List<String> closed) {
        RemoteEndpoint.Async remote = (RemoteEndpoint.Async) Proxy.newProxyInstance(
                WebSocketSpecTest.class.getClassLoader(),
                new Class<?>[]{RemoteEndpoint.Async.class},
                (proxy, method, args) -> {
                    if ("sendText".equals(method.getName())) {
                        sent.add((String) args[0]);
                    }
                    return null;
                });
        return (Session) Proxy.newProxyInstance(
                WebSocketSpecTest.class.getClassLoader(),
                new Class<?>[]{Session.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getId" -> id;
                    case "isOpen" -> true;
                    case "getRequestURI" -> URI.create(path);
                    case "getAsyncRemote" -> remote;
                    case "close" -> {
                        closed.add(id);
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "MockSession[" + id + "]";
                    default -> null;
                });
    }
}
