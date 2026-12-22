package com.example.cors.web;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.cors.CorsConfigLoader;
import org.tenonframework.web.cors.CorsConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies CORS driven by {@code web.cors} configuration in config.yml, including a preflight
 * request handled before route matching and header injection on a real controller response.
 *
 * @author Tang
 */
@TenonTest(properties = {
        "web.cors.allowed-origins[0]=https://from-config.example.com",
        "web.cors.max-age=90"
})
class CorsConfigFileTest {

    private static TenonHttpServer server;
    private static HttpClient client;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(CorsConfigFileTest.class, "com.example.cors.web");
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void configLoaderReadsCorsSection() {
        CorsConfiguration config = CorsConfigLoader.load();
        assertTrue(config.isEnabled());
        assertTrue(config.getAllowedOrigins().contains("https://from-config.example.com"));
        assertEquals(90L, config.getMaxAge());
        assertFalse(config.isAllowCredentials());
        assertTrue(config.getPathPatterns().contains("/cors/**"));
    }

    @Test
    void preflightIsShortCircuitedWithCorsHeaders() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.url("/cors/ping")))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "https://from-config.example.com")
                .header("Access-Control-Request-Method", "GET")
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(204, response.statusCode());
        assertEquals("https://from-config.example.com",
                response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
        assertEquals("GET, POST",
                response.headers().firstValue("Access-Control-Allow-Methods").orElse(null));
        assertEquals("90", response.headers().firstValue("Access-Control-Max-Age").orElse(null));
        assertEquals("Origin", response.headers().firstValue("Vary").orElse(null));
        assertEquals("", response.body());
    }

    @Test
    void actualRequestCarriesCorsHeaders() throws Exception {
        HttpResponse<String> response = server.get("/cors/ping",
                Map.of("Origin", "https://from-config.example.com"));
        assertEquals(200, response.statusCode());
        assertEquals("https://from-config.example.com",
                response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
        assertEquals("X-Config",
                response.headers().firstValue("Access-Control-Expose-Headers").orElse(null));
    }

    @Test
    void disallowedOriginGetsNoCorsHeader() throws Exception {
        HttpResponse<String> response = server.get("/cors/ping",
                Map.of("Origin", "https://evil.example.com"));
        assertEquals(200, response.statusCode());
        assertNull(response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    }

    @Test
    void requestWithoutOriginIsUntouched() throws Exception {
        HttpResponse<String> response = server.get("/cors/ping");
        assertEquals(200, response.statusCode());
        assertNull(response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    }

}
