package com.example.mvc.http;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HTTP interface test that exercises real JAX-RS style routes on a random port.
 *
 * @author Tang
 */
@TenonTest(properties = {
        "app.name=http-test",
        "web.multipart.max-file-size=3MB"
})
class UserControllerHttpTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(UserControllerHttpTest.class, "com.example.mvc");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void getReturnsUserAndRequestHeader() throws Exception {
        HttpResponse<String> response = server.get("/users/1");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Alice"));
        assertEquals("1", response.headers().firstValue("X-Tenon-Request-Id").orElse(null));
    }

    @Test
    void metaUsesExplicitResponse() throws Exception {
        HttpResponse<String> response = server.get("/users/meta");

        assertEquals(201, response.statusCode());
        assertEquals("/users/meta", response.headers().firstValue("X-Tenon-Path").orElse(null));
        assertTrue(response.body().contains("\"method\":\"GET\""));
    }

    @Test
    void downloadExportsUsersAsCsv() throws Exception {
        HttpResponse<String> response = server.get("/users/download");

        assertEquals(200, response.statusCode());
        String disposition = response.headers().firstValue("Content-Disposition").orElse("");
        assertTrue(disposition.startsWith("attachment"), disposition);
        assertTrue(disposition.contains(
                "filename*=UTF-8''%E7%94%A8%E6%88%B7%E5%88%97%E8%A1%A8.csv"), disposition);
        assertEquals("text/csv; charset=UTF-8",
                response.headers().firstValue("Content-Type").orElse(null));
        assertTrue(response.body().contains("id,name,email"));
        assertTrue(response.body().contains("1,\"Alice\",\"alice@example.com\""));
    }

    @Test
    void saveBindsJsonBody() throws Exception {
        HttpResponse<String> response = server.postJson("/users",
                "{\"id\":77,\"name\":\"Dave\",\"email\":\"dave@example.com\"}");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Dave"));
        assertTrue(response.body().contains("dave@example.com"));
    }

    @Test
    void secureEndpointHonorsInterceptor() throws Exception {
        HttpResponse<String> unauthorized = server.get("/users/secure");
        assertEquals(401, unauthorized.statusCode());

        HttpResponse<String> authorized = server.get("/users/secure",
                Map.of("X-Auth-Token", "test-token"));
        assertEquals(200, authorized.statusCode());
        assertTrue(authorized.body().contains("\"secure\":true"));
        assertEquals("passed", authorized.headers().firstValue("X-Auth").orElse(null));
    }

    @Test
    void unknownRouteReturnsNotFound() throws Exception {
        HttpResponse<String> response = server.get("/missing");
        assertEquals(404, response.statusCode());
    }

    @Test
    void configOverridesAreVisibleToHttpServer() {
        assertEquals("http-test", ConfigLoader.load().getName());
        assertEquals(3L * 1024 * 1024,
                ConfigLoader.load().getWeb().getMultipart().getMaxFileSize());
    }
}
