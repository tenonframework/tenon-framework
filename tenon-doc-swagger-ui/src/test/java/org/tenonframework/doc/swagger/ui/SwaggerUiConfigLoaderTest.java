package org.tenonframework.doc.swagger.ui;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SwaggerUiConfigLoader}.
 *
 * @author Tang
 */
class SwaggerUiConfigLoaderTest {

    @Test
    void defaultsFollowDocSwaggerPath() {
        SwaggerUiConfiguration config = SwaggerUiConfigLoader.load(Map.of(
                "app", Map.of("name", "demo"),
                "doc", Map.of("swagger", Map.of("path", "/docs/openapi.json"))));

        assertFalse(config.isEnabled());
        assertEquals(SwaggerUiConfiguration.DEFAULT_PATH, config.getPath());
        assertEquals("/docs/openapi.json", config.getDocPath());
        assertFalse(config.isDocPathConfigured());
        assertEquals(SwaggerUiConfiguration.DEFAULT_CACHE_SECONDS, config.getCacheSeconds());
        assertTrue(config.isTryItOutEnabled());
    }

    @Test
    void appliesFullConfigurationAndAliases() {
        SwaggerUiConfiguration config = SwaggerUiConfigLoader.load(Map.of(
                "app", Map.of("name", "demo"),
                "doc", Map.of(
                        "swagger", Map.of("path", "/v3/api-docs"),
                        "swagger-ui", Map.of(
                                "enabled", "false",
                                "path", "/api-docs/ui",
                                "doc-path", "/openapi/3.1",
                                "title", "API Debug Console",
                                "cache-seconds", "60",
                                "deep-linking", "false",
                                "try-it-out-enabled", "false",
                                "persist-authorization", "true",
                                "doc-expansion", "full"))));

        assertFalse(config.isEnabled());
        assertEquals("/api-docs/ui", config.getPath());
        assertEquals("/openapi/3.1", config.getDocPath());
        assertTrue(config.isDocPathConfigured());
        assertEquals("API Debug Console", config.getTitle());
        assertEquals(60L, config.getCacheSeconds());
        assertFalse(config.isDeepLinking());
        assertFalse(config.isTryItOutEnabled());
        assertTrue(config.isPersistAuthorization());
        assertEquals("full", config.getDocExpansion());
    }

    @Test
    void resolvesPlaceholdersAndCamelCaseKeys() {
        SwaggerUiConfiguration config = SwaggerUiConfigLoader.load(Map.of(
                "app", Map.of("name", "demo"),
                "ui", Map.of("base", "/portal"),
                "doc", Map.of("swaggerUi", Map.of(
                        "path", "${ui.base}/swagger",
                        "docPath", "${ui.base}/spec.json",
                        "cacheSeconds", "0"))));

        assertEquals("/portal/swagger", config.getPath());
        assertEquals("/portal/spec.json", config.getDocPath());
        assertEquals(0L, config.getCacheSeconds());
    }
}
