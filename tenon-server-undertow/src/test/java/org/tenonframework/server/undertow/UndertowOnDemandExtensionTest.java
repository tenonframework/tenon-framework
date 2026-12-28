package org.tenonframework.server.undertow;

import org.junit.jupiter.api.Test;
import org.tenonframework.server.ServerExtensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that {@code tenon-server-undertow} stays free of WebSocket implementation classes
 * and discovers no optional extension unless {@code tenon-server-undertow-websocket} is added.
 *
 * @author Tang
 */
class UndertowOnDemandExtensionTest {

    @Test
    void noWebSocketClassesOrExtensionOnClasspath() {
        assertTrue(ServerExtensions.load("undertow").isEmpty());
        assertFalse(classPresent("io.undertow.websockets.jsr.WebSocketDeploymentInfo"));
        assertFalse(classPresent("io.undertow.servlet.Servlets"));
        assertFalse(classPresent("org.tenonframework.server.websocket.WebSocketConfig"));
        assertEquals("undertow", new UndertowServer(null).name());
    }

    private static boolean classPresent(String name) {
        try {
            Class.forName(name, false, UndertowOnDemandExtensionTest.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
