package org.tenonframework.doc.swagger;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.Request;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SwaggerDocsFilter} request matching.
 *
 * @author Tang
 */
class SwaggerDocsFilterTest {

    @Test
    void matchesOnlyConfiguredPathAndGetWhenEnabled() {
        SwaggerConfiguration config = new SwaggerConfiguration();
        SwaggerDocsFilter filter = new SwaggerDocsFilter(null, config, new String[0]);

        assertTrue(filter.matches(request("GET", "/v3/api-docs")));
        assertFalse(filter.matches(request("POST", "/v3/api-docs")));
        assertFalse(filter.matches(request("GET", "/users")));
        assertTrue(filter.getConfiguration().isEnabled());
    }

    @Test
    void honorsCustomPathAndDisabledFlag() {
        SwaggerConfiguration config = new SwaggerConfiguration();
        config.setPath("/docs/openapi.json");
        SwaggerDocsFilter filter = new SwaggerDocsFilter(null, config, new String[0]);
        assertTrue(filter.matches(request("GET", "/docs/openapi.json")));
        assertFalse(filter.matches(request("GET", "/v3/api-docs")));

        config.setEnabled(false);
        assertFalse(filter.matches(request("GET", "/docs/openapi.json")));
    }

    private static Request request(String method, String path) {
        return (Request) Proxy.newProxyInstance(Request.class.getClassLoader(),
                new Class<?>[]{Request.class}, (proxy, m, args) -> switch (m.getName()) {
                    case "method" -> method;
                    case "path" -> path;
                    default -> null;
                });
    }
}
