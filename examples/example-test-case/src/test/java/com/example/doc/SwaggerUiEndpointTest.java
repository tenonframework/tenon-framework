package com.example.doc;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test verifying that {@code tenon-doc-swagger-ui} serves the embedded Swagger UI and
 * points it at the generated OpenAPI 3.1 document.
 *
 * @author Tang
 */
@TenonTest(properties = "app.name=swagger-ui-test")
class SwaggerUiEndpointTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(SwaggerUiEndpointTest.class, "com.example.mvc");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void servesEmbeddedSwaggerUiAssets() throws Exception {
        HttpResponse<String> index = server.get("/swagger-ui/");
        assertEquals(200, index.statusCode());
        assertTrue(index.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(index.body().contains("<base href=\"/swagger-ui/\" />"));
        assertTrue(index.body().contains("<title>Tenon Example Swagger UI</title>"));
        assertTrue(index.body().contains("swagger-ui-bundle.js"));

        HttpResponse<String> initializer = server.get("/swagger-ui/swagger-initializer.js");
        assertEquals(200, initializer.statusCode());
        assertTrue(initializer.headers().firstValue("Content-Type").orElse("")
                .contains("application/javascript"));
        assertTrue(initializer.body().contains("url: \"/v3/api-docs\""));
        assertTrue(initializer.body().contains("tryItOutEnabled: true"));

        HttpResponse<String> bundle = server.get("/swagger-ui/swagger-ui-bundle.js");
        assertEquals(200, bundle.statusCode());
        assertTrue(bundle.body().length() > 1000);
        assertEquals("max-age=60", bundle.headers().firstValue("Cache-Control").orElse(""));

        assertEquals(404, server.get("/swagger-ui/not-found.js").statusCode());
        assertEquals(404, server.get("/swagger-ui/../config.yml").statusCode());
    }
}
