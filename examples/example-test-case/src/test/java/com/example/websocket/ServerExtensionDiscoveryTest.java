package com.example.websocket;

import org.junit.jupiter.api.Test;
import org.tenonframework.server.ServerExtension;
import org.tenonframework.server.ServerExtensions;
import org.tenonframework.server.tomcat.websocket.TomcatWebSocketExtension;
import org.tenonframework.server.undertow.websocket.UndertowWebSocketExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that optional WebSocket extensions are discovered through ServiceLoader and
 * isolated by provider name.
 *
 * @author Tang
 */
class ServerExtensionDiscoveryTest {

    @Test
    void discoversOneWebSocketExtensionPerProvider() {
        List<ServerExtension<?>> undertow = ServerExtensions.load("undertow");
        List<ServerExtension<?>> tomcat = ServerExtensions.load("tomcat");
        assertEquals(1, undertow.size());
        assertEquals(1, tomcat.size());
        assertTrue(undertow.get(0) instanceof UndertowWebSocketExtension);
        assertTrue(tomcat.get(0) instanceof TomcatWebSocketExtension);
        assertEquals("undertow", undertow.get(0).providerName());
        assertEquals("tomcat", tomcat.get(0).providerName());
        assertTrue(ServerExtensions.load("other").isEmpty());
    }
}
