package org.tenonframework.doc.swagger;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.Context;
import org.tenonframework.web.route.Route;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SwaggerOpenApiGenerator}.
 *
 * @author Tang
 */
class SwaggerOpenApiGeneratorTest {

    @OpenAPIDefinition(
            info = @Info(title = "Annotated Title", summary = "From annotation",
                    version = "9.9.9", license = @License(name = "MIT", identifier = "MIT")),
            tags = @Tag(name = "users", description = "User management"))
    static class SampleApp {
    }

    @Tag(name = "users", description = "User management")
    @Path("/api/users")
    static class UserController {

        @GET
        @Path("/{id}")
        @Operation(summary = "Get user by id", operationId = "getUser",
                parameters = @Parameter(name = "X-Trace-Id", in = ParameterIn.HEADER,
                        description = "Correlation header"),
                responses = @ApiResponse(responseCode = "404", description = "Not found"))
        public User get(@PathParam("id") long id,
                        @Parameter(description = "Locale", example = "en-US")
                        @QueryParam("lang") String lang,
                        Context context) {
            return null;
        }

        @POST
        @Operation(summary = "Create user", deprecated = true,
                requestBody = @RequestBody(required = true,
                        content = @Content(schema = @Schema(implementation = User.class))))
        public User create(User user) {
            return null;
        }

        @GET
        @Path("/hidden")
        @Operation(hidden = true)
        public String hidden() {
            return null;
        }
    }

    @Schema(description = "A user entity")
    static class User {
        @Schema(description = "Primary key", example = "1001")
        private long id;

        @Schema(required = true, description = "Display name", maxLength = 64)
        private String name;

        @Schema(allowableValues = {"ACTIVE", "DISABLED"})
        private Status status;

        private List<String> roles;

        public long getId() {
            return id;
        }
    }

    enum Status {
        ACTIVE, DISABLED
    }

    private static List<Route> routes() throws NoSuchMethodException {
        Object controller = new UserController();
        Method get = UserController.class.getMethod("get", long.class, String.class,
                Context.class);
        Method create = UserController.class.getMethod("create", User.class);
        Method hidden = UserController.class.getMethod("hidden");
        return List.of(
                new Route("GET", "/api/users/{id}", controller, get,
                        new String[]{"api", "users", "{id}"}),
                new Route("POST", "/api/users", controller, create,
                        new String[]{"api", "users"}),
                new Route("GET", "/api/users/hidden", controller, hidden,
                        new String[]{"api", "users", "hidden"}));
    }

    @Test
    void generatesOpenApi31DocumentFromRoutesAndAnnotations() throws Exception {
        SwaggerConfiguration config = new SwaggerConfiguration();
        config.setTitle("Tenon Demo");
        config.setVersion("1.2.3");
        config.setSummary("Demo API");
        config.setContactName("Tenon Team");
        config.setLicenseIdentifier("Apache-2.0");
        config.getServers().add("https://api.example.com");
        config.getTags().put("users", "User operations");
        config.getSecuritySchemes().put("bearerAuth", scheme("http", "bearer", "JWT"));
        config.getSecurity().add("bearerAuth");

        String json = new SwaggerOpenApiGenerator(config,
                new String[]{"org.tenonframework.doc.swagger"}).generateDocument(routes());
        JsonNode root = Json31.mapper().readTree(json);

        assertEquals("3.1.0", root.get("openapi").asText());
        assertEquals(SwaggerConfiguration.JSON_SCHEMA_DIALECT,
                root.get("jsonSchemaDialect").asText());
        assertEquals("Tenon Demo", root.get("info").get("title").asText());
        assertEquals("1.2.3", root.get("info").get("version").asText());
        assertEquals("Demo API", root.get("info").get("summary").asText());
        assertEquals("Tenon Team", root.get("info").get("contact").get("name").asText());
        assertEquals("Apache-2.0", root.get("info").get("license").get("identifier").asText());
        assertEquals("https://api.example.com", root.get("servers").get(0).get("url").asText());
        assertEquals("User operations", root.get("tags").get(0).get("description").asText());
        assertEquals("http", root.get("components").get("securitySchemes")
                .get("bearerAuth").get("type").asText());
        assertTrue(root.get("security").get(0).has("bearerAuth"));

        JsonNode paths = root.get("paths");
        assertEquals(2, paths.size());
        assertFalse(paths.has("/api/users/hidden"));

        JsonNode get = paths.get("/api/users/{id}").get("get");
        assertEquals("getUser", get.get("operationId").asText());
        assertEquals("Get user by id", get.get("summary").asText());
        assertEquals("users", get.get("tags").get(0).asText());
        assertEquals(3, get.get("parameters").size());
        assertEquals("X-Trace-Id", get.get("parameters").get(2).get("name").asText());
        assertEquals("header", get.get("parameters").get(2).get("in").asText());
        assertEquals("Correlation header",
                get.get("parameters").get(2).get("description").asText());
        assertEquals("id", get.get("parameters").get(0).get("name").asText());
        assertEquals("path", get.get("parameters").get(0).get("in").asText());
        assertTrue(get.get("parameters").get(0).get("required").asBoolean());
        assertEquals("integer", get.get("parameters").get(0).get("schema").get("type").asText());
        assertEquals("lang", get.get("parameters").get(1).get("name").asText());
        assertEquals("query", get.get("parameters").get(1).get("in").asText());
        assertEquals("Locale", get.get("parameters").get(1).get("description").asText());
        assertTrue(get.get("responses").has("200"));
        assertTrue(get.get("responses").has("404"));
        assertEquals("Not found", get.get("responses").get("404").get("description").asText());
        assertTrue(get.get("responses").get("200").get("content").get("application/json")
                .get("schema").get("$ref").asText().endsWith("/User"));

        JsonNode post = paths.get("/api/users").get("post");
        assertTrue(post.get("deprecated").asBoolean());
        assertEquals("Create user", post.get("summary").asText());
        assertTrue(post.get("requestBody").get("required").asBoolean());
        assertEquals("#/components/schemas/User", post.get("requestBody")
                .get("content").get("application/json").get("schema").get("$ref").asText());

        JsonNode user = root.get("components").get("schemas").get("User");
        assertEquals("object", user.get("type").asText());
        assertEquals("A user entity", user.get("description").asText());
        assertTrue(user.get("required").toString().contains("name"));
        assertEquals("Display name",
                user.get("properties").get("name").get("description").asText());
        assertEquals(64, user.get("properties").get("name").get("maxLength").asInt());
        assertFalse(user.get("properties").get("id").has("maxLength"));
        assertFalse(user.get("properties").get("status").has("maxLength"));
        assertEquals("1001", user.get("properties").get("id").get("example").asText());
        assertEquals("array", user.get("properties").get("roles").get("type").asText());
        assertEquals("string", user.get("properties").get("roles")
                .get("items").get("type").asText());
        assertTrue(user.get("properties").get("status").get("enum").toString()
                .contains("ACTIVE"));
    }

    @Test
    void usesOpenApiDefinitionWhenConfigTitleNotExplicit() throws Exception {
        SwaggerConfiguration config = new SwaggerConfiguration();
        String json = new SwaggerOpenApiGenerator(config,
                new String[]{"org.tenonframework.doc.swagger"}).generateDocument(routes());
        JsonNode root = Json31.mapper().readTree(json);
        assertEquals("Annotated Title", root.get("info").get("title").asText());
        assertEquals("9.9.9", root.get("info").get("version").asText());
        assertEquals("MIT", root.get("info").get("license").get("identifier").asText());
    }

    @Test
    void filtersPathsAndSupportsYamlFormat() throws Exception {
        SwaggerConfiguration config = new SwaggerConfiguration();
        config.setFormat("yaml");
        config.getIncludePaths().add("/api/**");
        config.getExcludePaths().add("/api/users/{id}");
        String yaml = new SwaggerOpenApiGenerator(config, new String[0])
                .generateDocument(routes());
        assertTrue(yaml.contains("openapi: 3.1.0"));
        assertTrue(yaml.contains("/api/users:"));
        assertFalse(yaml.contains("/api/users/{id}"));
    }

    private static SwaggerConfiguration.SecuritySchemeConfig scheme(String type, String scheme,
                                                                    String bearerFormat) {
        SwaggerConfiguration.SecuritySchemeConfig config =
                new SwaggerConfiguration.SecuritySchemeConfig();
        config.setType(type);
        config.setScheme(scheme);
        config.setBearerFormat(bearerFormat);
        return config;
    }
}
