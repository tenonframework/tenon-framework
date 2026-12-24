package com.example.websocket;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.websocket.WebSocketConfigLoader;
import org.tenonframework.web.websocket.WebSocketConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for WebSocket settings and config.yml parsing.
 *
 * @author Tang
 */
class WebSocketConfigurationTest {

    @Test
    void defaultsAreConventional() {
        WebSocketConfiguration config = new WebSocketConfiguration();
        assertTrue(config.isEnabled());
        assertEquals("/ws", config.getPath());
        assertTrue(config.getSubprotocols().isEmpty());
        assertEquals(65536, config.getMaxFrameSize());
        assertEquals(10000L, config.getHandshakeTimeoutMillis());
        assertEquals(0, config.getIdleTimeoutSeconds());
        assertTrue(config.getAllowedOrigins().isEmpty());
        assertFalse(config.isCheckStartsWith());
        assertTrue(config.isDropPongFrames());
        assertFalse(config.isHandleCloseFrames());
        assertTrue(config.isDispatchToBusinessPool());
    }

    @Test
    void settersClampInvalidValues() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setPath("  chat  ")
                .setMaxFrameSize(-5)
                .setHandshakeTimeoutMillis(-1)
                .setIdleTimeoutSeconds(-10);
        assertEquals("/chat", config.getPath());
        assertEquals(1, config.getMaxFrameSize());
        assertEquals(0L, config.getHandshakeTimeoutMillis());
        assertEquals(0, config.getIdleTimeoutSeconds());
        config.setPath(null);
        assertEquals("/ws", config.getPath());
    }

    @Test
    void listsAreTrimmedAndDefensivelyCopied() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setSubprotocols(" chat ", "", null, "json")
                .setAllowedOrigins(" https://example.com ", "");
        assertEquals(2, config.getSubprotocols().size());
        assertEquals("chat", config.getSubprotocols().get(0));
        assertEquals(1, config.getAllowedOrigins().size());
    }

    @Test
    void protocolConfigReflectsSettings() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setPath("/socket")
                .setSubprotocols("chat", "json")
                .setMaxFrameSize(1024)
                .setHandshakeTimeoutMillis(2000)
                .setCheckStartsWith(true)
                .setDropPongFrames(false)
                .setHandleCloseFrames(false)
                .setAllowedOrigins("https://example.com");
        assertEquals("/socket", config.toProtocolConfig().websocketPath());
        assertEquals("chat,json", config.toProtocolConfig().subprotocols());
        assertEquals(1024, config.toProtocolConfig().decoderConfig().maxFramePayloadLength());
        assertEquals(2000L, config.toProtocolConfig().handshakeTimeoutMillis());
        assertTrue(config.toProtocolConfig().checkStartsWith());
        assertFalse(config.toProtocolConfig().dropPongFrames());
        assertFalse(config.toProtocolConfig().handleCloseFrames());
        assertTrue(config.toProtocolConfig().allowedOrigins().contains("https://example.com"));
    }

    @Test
    void loaderAcceptsKebabCaseAndLists() {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("enabled", "false");
        section.put("path", "socket");
        section.put("subprotocols", java.util.Arrays.asList("chat", "json"));
        section.put("max-frame-size", 4096);
        section.put("handshake-timeout-millis", "3000");
        section.put("idle-timeout-seconds", 30);
        section.put("allowed-origins", "https://a.example.com,https://b.example.com");
        section.put("check-starts-with", true);
        section.put("drop-pong-frames", false);
        section.put("handle-close-frames", false);
        section.put("dispatch-to-business-pool", false);
        WebSocketConfiguration config = WebSocketConfigLoader.from(section);
        assertFalse(config.isEnabled());
        assertEquals("/socket", config.getPath());
        assertEquals(2, config.getSubprotocols().size());
        assertEquals(4096, config.getMaxFrameSize());
        assertEquals(3000L, config.getHandshakeTimeoutMillis());
        assertEquals(30, config.getIdleTimeoutSeconds());
        assertEquals(2, config.getAllowedOrigins().size());
        assertTrue(config.isCheckStartsWith());
        assertFalse(config.isDropPongFrames());
        assertFalse(config.isHandleCloseFrames());
        assertFalse(config.isDispatchToBusinessPool());
    }

    @Test
    void loaderAcceptsCamelCaseAndWebWrapper() {
        Map<String, Object> websocket = new LinkedHashMap<>();
        websocket.put("maxFrameSize", 8192);
        websocket.put("checkStartsWith", true);
        Map<String, Object> web = new LinkedHashMap<>();
        web.put("websocket", websocket);
        WebSocketConfiguration config = WebSocketConfigLoader.from(web);
        assertEquals(8192, config.getMaxFrameSize());
        assertTrue(config.isCheckStartsWith());
    }

    @Test
    void loaderReadsTestClasspathConfig() {
        WebSocketConfiguration config = WebSocketConfigLoader.load();
        assertTrue(config.isEnabled());
        assertEquals("/ws", config.getPath());
        assertTrue(config.getSubprotocols().contains("chat"));
        assertTrue(config.isCheckStartsWith());
        assertTrue(config.isDispatchToBusinessPool());
    }
}
