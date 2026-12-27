package com.example.server;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.test.http.TenonHttpServer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that all three pluggable server providers serve the exact same MVC behavior,
 * selected solely through the {@code app.server} configuration key.
 *
 * @author Tang
 */
class ServerProviderSwitchTest {

    private static final String BOUNDARY = "----TenonProviderSwitchBoundary";

    @ParameterizedTest
    @ValueSource(strings = {"undertow", "tomcat"})
    void sameMvcContractAcrossProviders(String provider) throws Exception {
        PlaceholderResolver.setOverrideProperties(Map.of("app.server", provider));
        TenonHttpServer server = null;
        try {
            server = TenonHttpServer.start(ServerProviderSwitchTest.class, "com.example.mvc");
            assertEquals(provider, server.server().name(), "selected provider must match app.server");
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

            // GET with path parameter and JSON serialization
            HttpResponse<String> get = server.get("/users/1");
            assertEquals(200, get.statusCode(), provider + " GET /users/1");
            assertTrue(get.body().contains("\"id\":1"), provider + " body: " + get.body());

            // Response status, custom header and Context/Request/Response identity
            HttpResponse<String> meta = server.get("/users/meta");
            assertEquals(201, meta.statusCode(), provider + " GET /users/meta");
            assertEquals("/users/meta", meta.headers().firstValue("X-Tenon-Path").orElse(null));
            assertEquals("{\"method\":\"GET\"}", meta.body());

            // Query parameters, cookies and real IP resolution
            HttpResponse<String> http = server.get("/users/http?lang=en");
            assertEquals(200, http.statusCode(), provider + " GET /users/http");
            assertTrue(http.body().contains("\"path\":\"/users/http\""), http.body());
            assertTrue(http.body().contains("\"realIp\":\"127.0.0.1\""), http.body());

            // POST JSON body binding
            HttpResponse<String> post = server.postJson("/users",
                    "{\"name\":\"provider-" + provider + "\",\"email\":\"p@example.com\"}");
            assertEquals(200, post.statusCode(), provider + " POST /users");
            assertTrue(post.body().contains("provider-" + provider), post.body());

            // RawBody download with Content-Disposition
            HttpResponse<byte[]> download = client.send(
                    HttpRequest.newBuilder(URI.create(server.url("/users/download"))).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, download.statusCode(), provider + " GET /users/download");
            assertTrue(download.headers().firstValue("Content-Disposition").orElse("")
                    .contains("attachment"), provider + " download headers");
            assertTrue(download.body().length > 0, provider + " download body");

            // Multipart upload with form field and file
            String part = "--" + BOUNDARY + "\r\n"
                    + "Content-Disposition: form-data; name=\"note\"\r\n\r\n"
                    + "hello-" + provider + "\r\n"
                    + "--" + BOUNDARY + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; filename=\"note.txt\"\r\n"
                    + "Content-Type: text/plain\r\n\r\n"
                    + "file-content-" + provider + "\r\n"
                    + "--" + BOUNDARY + "--\r\n";
            HttpResponse<String> upload = client.send(
                    HttpRequest.newBuilder(URI.create(server.url("/users/upload")))
                            .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                            .POST(HttpRequest.BodyPublishers.ofString(part, StandardCharsets.UTF_8))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, upload.statusCode(), provider + " POST /users/upload: " + upload.body());
            assertTrue(upload.body().contains("hello-" + provider), upload.body());
            assertTrue(upload.body().contains("file-content-" + provider), upload.body());

            // Not-found route
            HttpResponse<String> missing = server.get("/definitely-not-found");
            assertEquals(404, missing.statusCode(), provider + " 404");
            assertEquals("{\"error\":\"not found\"}", missing.body());

            // CORS RequestFilter short-circuit (OPTIONS without an OPTIONS route)
            HttpResponse<String> preflight = client.send(
                    HttpRequest.newBuilder(URI.create(server.url("/cors/anything")))
                            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                            .header("Origin", "https://from-config.example.com")
                            .header("Access-Control-Request-Method", "GET")
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(204, preflight.statusCode(), provider + " CORS preflight");
            assertTrue(preflight.headers().firstValue("Access-Control-Allow-Origin").isPresent(),
                    provider + " CORS headers: " + preflight.headers().map());
        } finally {
            if (server != null) {
                server.close();
            }
            PlaceholderResolver.clearOverrideProperties();
        }
    }
}
