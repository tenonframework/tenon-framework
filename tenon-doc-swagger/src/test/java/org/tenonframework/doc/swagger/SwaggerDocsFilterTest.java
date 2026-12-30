package org.tenonframework.doc.swagger;

import com.google.inject.Guice;
import com.google.inject.Injector;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.Request;
import org.tenonframework.web.route.DynamicRouteRegistry;
import org.tenonframework.web.route.ResourceScanner;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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
        config.setEnabled(true);
        SwaggerDocsFilter filter = new SwaggerDocsFilter(null, config, new String[0]);

        assertTrue(filter.matches(request("GET", "/v3/api-docs")));
        assertFalse(filter.matches(request("POST", "/v3/api-docs")));
        assertFalse(filter.matches(request("GET", "/users")));
        assertTrue(filter.getConfiguration().isEnabled());
    }

    @Test
    void honorsCustomPathAndDisabledFlag() {
        SwaggerConfiguration config = new SwaggerConfiguration();
        config.setEnabled(true);
        config.setPath("/docs/openapi.json");
        SwaggerDocsFilter filter = new SwaggerDocsFilter(null, config, new String[0]);
        assertTrue(filter.matches(request("GET", "/docs/openapi.json")));
        assertFalse(filter.matches(request("GET", "/v3/api-docs")));

        config.setEnabled(false);
        assertFalse(filter.matches(request("GET", "/docs/openapi.json")));
    }

    @Test
    void mergesDynamicRoutesAndRefreshesCachedDocumentWhenRegistryChanges() {
        DynamicRouteRegistry registry = new DynamicRouteRegistry();
        Injector injector = Guice.createInjector(
                binder -> binder.bind(DynamicRouteRegistry.class).toInstance(registry));
        SwaggerConfiguration config = new SwaggerConfiguration();
        config.setFormat("json");
        SwaggerDocsFilter filter = new SwaggerDocsFilter(injector, config,
                new String[]{"no.such.package"});

        byte[] initial = filter.document();
        assertFalse(text(initial).contains("/dynamic/hello"));

        registry.update(ResourceScanner.scanController(new DynamicController()));
        byte[] withDynamic = filter.document();
        assertTrue(text(withDynamic).contains("/dynamic/hello"));
        assertSame(withDynamic, filter.document(),
                "document must be served from cache while the registry revision is unchanged");

        registry.update(ResourceScanner.scanController(new OtherDynamicController()));
        String updated = text(filter.document());
        assertFalse(updated.contains("/dynamic/hello"));
        assertTrue(updated.contains("/other/ping"));

        registry.clear();
        assertFalse(text(filter.document()).contains("/other/ping"));
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /**
     * Controller registered dynamically during the test.
     *
     * @author Tang
     */
    @Path("/dynamic")
    public static class DynamicController {

        /**
         * Dynamic endpoint.
         * @return the payload
         */
        @GET
        @Path("/hello")
        public String hello() {
            return "hello";
        }
    }

    /**
     * Replacement controller used to check cache invalidation.
     *
     * @author Tang
     */
    @Path("/other")
    public static class OtherDynamicController {

        /**
         * Replacement endpoint.
         * @return the payload
         */
        @GET
        @Path("/ping")
        public String ping() {
            return "pong";
        }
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
