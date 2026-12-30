package org.tenonframework.doc.swagger;

import org.junit.jupiter.api.Test;
import org.tenonframework.core.config.ConfigResources;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SwaggerConfigLoader}.
 *
 * @author Tang
 */
class SwaggerConfigLoaderTest {

    @Test
    void defaultsWhenSectionAbsent() {
        SwaggerConfiguration config = SwaggerConfigLoader.load(Map.of("app", Map.of("name", "demo")));
        assertFalse(config.isEnabled());
        assertEquals("/v3/api-docs", config.getPath());
        assertEquals("json", config.getFormat());
        assertTrue(config.isPretty());
        assertEquals("demo API", config.getTitle());
        assertFalse(config.isTitleConfigured());
        assertEquals("1.0.0", config.getVersion());
        assertEquals("API", SwaggerConfigLoader.load(Map.of()).getTitle());
    }

    @Test
    void parsesFullDocSwaggerSection() {
        Map<String, Object> swagger = new java.util.LinkedHashMap<>();
        swagger.put("enabled", "false");
        swagger.put("path", "api/openapi.json");
        swagger.put("format", "YAML");
        swagger.put("pretty", false);
        swagger.put("title", "Tenon Demo API");
        swagger.put("summary", "OpenAPI 3.1 demo");
        swagger.put("version", "2.1.0");
        swagger.put("description", "Sample description");
        swagger.put("terms-of-service", "https://example.com/terms");
        swagger.put("contact", Map.of("name", "Team", "url", "https://example.com",
                "email", "dev@example.com"));
        swagger.put("license", Map.of("name", "Apache-2.0", "identifier", "Apache-2.0"));
        swagger.put("servers", List.of("https://api.example.com"));
        swagger.put("include-paths", List.of("/api/**"));
        swagger.put("exclude-paths", List.of("/api/internal/**"));
        swagger.put("tags", Map.of("users", "User operations"));
        swagger.put("security", List.of("bearerAuth"));
        swagger.put("security-schemes", Map.of("bearerAuth", Map.of(
                "type", "http", "scheme", "bearer", "bearer-format", "JWT",
                "description", "JWT token")));
        Map<String, Object> root = Map.of(
                "app", Map.of("name", "demo"),
                "doc", Map.of("swagger", swagger));

        SwaggerConfiguration config = SwaggerConfigLoader.load(root);
        assertFalse(config.isEnabled());
        assertEquals("/api/openapi.json", config.getPath());
        assertEquals("yaml", config.getFormat());
        assertFalse(config.isPretty());
        assertTrue(config.isTitleConfigured());
        assertEquals("Tenon Demo API", config.getTitle());
        assertEquals("OpenAPI 3.1 demo", config.getSummary());
        assertEquals("2.1.0", config.getVersion());
        assertEquals("Sample description", config.getDescription());
        assertEquals("https://example.com/terms", config.getTermsOfService());
        assertEquals("Team", config.getContactName());
        assertEquals("dev@example.com", config.getContactEmail());
        assertEquals("Apache-2.0", config.getLicenseIdentifier());
        assertEquals(List.of("https://api.example.com"), config.getServers());
        assertEquals(List.of("/api/**"), config.getIncludePaths());
        assertEquals(List.of("/api/internal/**"), config.getExcludePaths());
        assertEquals("User operations", config.getTags().get("users"));
        assertEquals(List.of("bearerAuth"), config.getSecurity());
        SwaggerConfiguration.SecuritySchemeConfig scheme =
                config.getSecuritySchemes().get("bearerAuth");
        assertNotNull(scheme);
        assertEquals("http", scheme.getType());
        assertEquals("bearer", scheme.getScheme());
        assertEquals("JWT", scheme.getBearerFormat());
    }

    @Test
    void resolvesPlaceholdersAndExternalOverrides() {
        Map<String, Object> root = Map.of(
                "app", Map.of("name", "demo"),
                "doc", Map.of("swagger", Map.of("title", "${app.name} Docs")));
        SwaggerConfiguration config = ConfigResources.withRoot(root,
                () -> SwaggerConfigLoader.load());
        assertEquals("demo Docs", config.getTitle());
    }

    @Test
    void acceptsCamelCaseAliases() {
        Map<String, Object> root = Map.of(
                "doc", Map.of("swagger", Map.of(
                        "termsOfService", "https://example.com/tos",
                        "includePaths", List.of("/v1/**"),
                        "securitySchemes", Map.of("apiKey", Map.of(
                                "type", "apiKey", "in", "header", "name", "X-API-Key")))));
        SwaggerConfiguration config = SwaggerConfigLoader.load(root);
        assertEquals("https://example.com/tos", config.getTermsOfService());
        assertEquals(List.of("/v1/**"), config.getIncludePaths());
        assertEquals("X-API-Key", config.getSecuritySchemes().get("apiKey").getName());
    }
}
