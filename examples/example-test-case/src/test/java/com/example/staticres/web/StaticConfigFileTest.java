package com.example.staticres.web;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.staticres.StaticConfigLoader;
import org.tenonframework.web.staticres.StaticConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies static resource mapping driven by {@code web.static} configuration in config.yml,
 * including classpath locations, content types, cache headers, fall-through to controller routes
 * and path traversal protection.
 *
 * @author Tang
 */
@TenonTest
class StaticConfigFileTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(StaticConfigFileTest.class, "com.example.staticres.web");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void configLoaderReadsStaticSection() {
        StaticConfiguration config = StaticConfigLoader.load();
        assertTrue(config.isEnabled());
        assertEquals("/assets/**", config.getPathPattern());
        assertEquals(60L, config.getCacheSeconds());
        assertEquals(1, config.getLocations().size());
        assertTrue(config.getLocations().get(0).contains("classpath:/static"));
    }

    @Test
    void servesClasspathFileWithContentTypeAndCacheHeader() throws Exception {
        HttpResponse<String> response = server.get("/assets/hello.txt");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("hello from classpath static"));
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith("text/plain"), "unexpected Content-Type: " + contentType);
        assertEquals("max-age=60", response.headers().firstValue("Cache-Control").orElse(null));
    }

    @Test
    void servesNestedClasspathFile() throws Exception {
        HttpResponse<String> response = server.get("/assets/sub/nested.txt");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("nested static file"));
    }

    @Test
    void missingStaticFileFallsThroughToControllerRoute() throws Exception {
        HttpResponse<String> response = server.get("/assets/route");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("from"));
        assertTrue(response.body().contains("controller"));
    }

    @Test
    void pathTraversalIsRejected() throws Exception {
        HttpResponse<String> response = server.get("/assets/%2e%2e/config.yml");
        assertFalse(response.statusCode() == 200, "traversal must not expose config.yml");
    }

    @Test
    void headRequestHasNoBody() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.url("/assets/hello.txt")))
                .method("HEAD", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("", response.body());
    }
}
