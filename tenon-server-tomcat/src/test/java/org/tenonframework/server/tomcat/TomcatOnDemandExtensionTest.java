package org.tenonframework.server.tomcat;

import org.junit.jupiter.api.Test;
import org.tenonframework.server.ServerExtensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that {@code tenon-server-tomcat} stays free of WebSocket implementation classes
 * and discovers no optional extension unless {@code tenon-server-tomcat-websocket} is added.
 *
 * @author Tang
 */
class TomcatOnDemandExtensionTest {

    @Test
    void noWebSocketClassesOrExtensionOnClasspath() {
        assertTrue(ServerExtensions.load("tomcat").isEmpty());
        assertFalse(classPresent("org.apache.tomcat.websocket.server.WsSci"));
        assertFalse(classPresent("org.tenonframework.server.websocket.WebSocketConfig"));
        assertEquals("tomcat", new TomcatServer(null).name());
    }

    private static boolean classPresent(String name) {
        try {
            Class.forName(name, false, TomcatOnDemandExtensionTest.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
