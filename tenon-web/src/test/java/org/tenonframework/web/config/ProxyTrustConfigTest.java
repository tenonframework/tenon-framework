package org.tenonframework.web.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for trusted proxy client IP resolution.
 *
 * @author Tang
 */
class ProxyTrustConfigTest {

    @Test
    void ignoresForwardedHeadersByDefault() {
        ProxyTrustConfig config = ProxyTrustConfig.disabled();
        assertFalse(config.isEnabled());
        assertEquals("203.0.113.5", config.resolveClientIp("/203.0.113.5:54321",
                header -> "1.2.3.4"));
    }

    @Test
    void resolvesRightmostUntrustedHopFromTrustedProxyChain() {
        ProxyTrustConfig config = ProxyTrustConfig.from("10.0.0.0/8", "192.168.1.10");
        assertTrue(config.isTrusted("10.1.2.3"));
        assertTrue(config.isTrusted("192.168.1.10"));
        assertFalse(config.isTrusted("203.0.113.9"));
        assertEquals("203.0.113.9", config.resolveClientIp("10.0.0.1",
                header -> "1.2.3.4, 203.0.113.9"));
        assertEquals("203.0.113.9", config.resolveClientIp("10.0.0.1",
                header -> "203.0.113.9"));
    }

    @Test
    void rejectsForwardedHeadersFromUntrustedPeer() {
        ProxyTrustConfig config = ProxyTrustConfig.from("10.0.0.0/8");
        assertEquals("203.0.113.5", config.resolveClientIp("203.0.113.5",
                header -> "1.2.3.4"));
    }

    @Test
    void refusesTrustAllProxyConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> ProxyTrustConfig.from("*"));
        assertThrows(IllegalArgumentException.class, () -> ProxyTrustConfig.from("0.0.0.0/0"));
    }

    @Test
    void loadsTrustedProxiesFromConfigurationRoot() {
        ProxyTrustConfig config = ProxyTrustConfig.load(Map.of(
                "web", Map.of("trusted-proxies", java.util.List.of("127.0.0.1", "10.0.0.0/8"))));
        assertEquals("198.51.100.7", config.resolveClientIp("127.0.0.1",
                header -> "198.51.100.7, 10.0.0.2"));
    }
}
