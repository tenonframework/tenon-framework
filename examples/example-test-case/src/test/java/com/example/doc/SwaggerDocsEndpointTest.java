package com.example.doc;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json31;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test verifying that {@code doc.swagger.*} exposes a generated OpenAPI 3.1
 * document over HTTP.
 *
 * @author Tang
 */
@TenonTest(properties = "app.name=swagger-docs-test")
class SwaggerDocsEndpointTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(SwaggerDocsEndpointTest.class, "com.example.mvc");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void servesOpenApi31Json() throws Exception {
        HttpResponse<String> response = server.get("/v3/api-docs");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type")
                .orElse("").contains("application/vnd.oai.openapi+json;version=3.1.0"));
        JsonNode root = Json31.mapper().readTree(response.body());
        assertEquals("3.1.0", root.get("openapi").asText());
        assertEquals("https://spec.openapis.org/oas/3.1/dialect/base",
                root.get("jsonSchemaDialect").asText());
        assertEquals("Tenon Example API", root.get("info").get("title").asText());
        assertEquals("1.0.0", root.get("info").get("version").asText());
        assertEquals("http://localhost:8080",
                root.get("servers").get(0).get("url").asText());
        assertTrue(root.get("paths").has("/users/{id}"));
        assertTrue(root.get("paths").has("/users"));
        assertTrue(root.get("paths").get("/users/{id}").get("get").has("parameters"));
        assertEquals("#/components/schemas/User", root.get("paths").get("/users")
                .get("post").get("requestBody").get("content")
                .get("application/json").get("schema").get("$ref").asText());
        assertTrue(root.get("components").get("schemas").has("User"));
    }
}
