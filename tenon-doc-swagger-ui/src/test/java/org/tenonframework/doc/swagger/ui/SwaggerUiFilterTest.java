package org.tenonframework.doc.swagger.ui;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.RawBody;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SwaggerUiFilter}, {@link SwaggerUiAssets} and {@link SwaggerUiInitializer}.
 *
 * @author Tang
 */
class SwaggerUiFilterTest {

    private final SwaggerUiAssets assets = new SwaggerUiAssets();

    @Test
    void discoversWebJarAndServesIndexAndInitializer() {
        assertTrue(assets.available(), "org.webjars:swagger-ui must be on the test classpath");
        SwaggerUiFilter filter = new SwaggerUiFilter(
                new SwaggerUiConfiguration().setEnabled(true), assets);

        assertTrue(filter.matches(request("GET", "/swagger-ui")));
        assertTrue(filter.matches(request("GET", "/swagger-ui/")));
        assertTrue(filter.matches(request("HEAD", "/swagger-ui/swagger-ui.css")));
        assertFalse(filter.matches(request("POST", "/swagger-ui/")));
        assertFalse(filter.matches(request("GET", "/users")));

        CapturingResponse index = invoke(filter, "GET", "/swagger-ui");
        assertEquals(200, index.status);
        String html = text(index);
        assertTrue(html.contains("<base href=\"/swagger-ui/\" />"));
        assertTrue(html.contains("<title>Swagger UI</title>"));
        assertTrue(html.contains("swagger-ui-bundle.js"));
        assertEquals("no-cache", index.headers.get("Cache-Control"));
        assertEquals("nosniff", index.headers.get("X-Content-Type-Options"));

        CapturingResponse initializer = invoke(filter, "GET", "/swagger-ui/swagger-initializer.js");
        assertEquals(200, initializer.status);
        String js = text(initializer);
        assertTrue(js.contains("url: \"/v3/api-docs\""));
        assertTrue(js.contains("tryItOutEnabled: true"));
        assertTrue(js.contains("deepLinking: true"));
        assertEquals("application/javascript; charset=UTF-8",
                initializer.headers.get("Content-Type"));

        CapturingResponse bundle = invoke(filter, "GET", "/swagger-ui/swagger-ui-bundle.js");
        assertEquals(200, bundle.status);
        assertTrue(bundle.bytes().length > 1000);
        assertEquals("max-age=3600", bundle.headers.get("Cache-Control"));
    }

    @Test
    void honorsCustomPathDocPathAndDisabledFlag() {
        SwaggerUiConfiguration config = new SwaggerUiConfiguration()
                .setEnabled(true)
                .setPath("/docs/ui")
                .setDocPath("/openapi.json")
                .setTitle("Debug Console")
                .setCacheSeconds(0)
                .setTryItOutEnabled(false);
        SwaggerUiFilter filter = new SwaggerUiFilter(config, assets);

        assertFalse(filter.matches(request("GET", "/swagger-ui")));
        assertTrue(filter.matches(request("GET", "/docs/ui")));

        CapturingResponse index = invoke(filter, "GET", "/docs/ui/");
        assertEquals(200, index.status);
        assertTrue(text(index).contains("<base href=\"/docs/ui/\" />"));
        assertTrue(text(index).contains("<title>Debug Console</title>"));

        CapturingResponse initializer = invoke(filter, "GET", "/docs/ui/swagger-initializer.js");
        assertTrue(text(initializer).contains("url: \"/openapi.json\""));
        assertTrue(text(initializer).contains("tryItOutEnabled: false"));

        CapturingResponse css = invoke(filter, "GET", "/docs/ui/swagger-ui.css");
        assertEquals(200, css.status);
        assertEquals("no-cache", css.headers.get("Cache-Control"));

        config.setEnabled(false);
        assertFalse(filter.matches(request("GET", "/docs/ui")));
    }

    @Test
    void rejectsTraversalAndMissingResources() {
        SwaggerUiFilter filter = new SwaggerUiFilter(new SwaggerUiConfiguration(), assets);

        assertEquals(404, invoke(filter, "GET", "/swagger-ui/not-found.js").status);
        assertEquals(404, invoke(filter, "GET", "/swagger-ui/../config.yml").status);
        assertEquals(404, invoke(filter, "GET", "/swagger-ui/%2e%2e/config.yml").status);
        assertEquals(404, invoke(filter, "GET", "/swagger-ui/sub/../../config.yml").status);

        assertFalse(SwaggerUiAssets.safeRelativePath("../config.yml"));
        assertFalse(SwaggerUiAssets.safeRelativePath("a\\b.js"));
        assertFalse(SwaggerUiAssets.safeRelativePath("/swagger-ui.css"));
        assertTrue(SwaggerUiAssets.safeRelativePath("swagger-ui-bundle.js"));
    }

    @Test
    void refusesUnsafeDocPathInInitializer() {
        SwaggerUiConfiguration config = new SwaggerUiConfiguration().setDocPath("javascript:alert(1)");
        assertThrows(IllegalArgumentException.class, () -> SwaggerUiInitializer.render(config));
        config.setDocPath("/v3/api-docs\"; alert(1); //");
        assertThrows(IllegalArgumentException.class, () -> SwaggerUiInitializer.render(config));
    }

    private static CapturingResponse invoke(SwaggerUiFilter filter, String method, String path) {
        CapturingResponse response = new CapturingResponse();
        Context context = new Context() {
            @Override
            public Request request() {
                return SwaggerUiFilterTest.request(method, path);
            }

            @Override
            public Response response() {
                return response;
            }
        };
        assertFalse(filter.filter(context));
        return response;
    }

    private static Request request(String method, String path) {
        return (Request) Proxy.newProxyInstance(Request.class.getClassLoader(),
                new Class<?>[]{Request.class}, (proxy, m, args) -> switch (m.getName()) {
                    case "method" -> method;
                    case "path" -> path;
                    default -> null;
                });
    }

    private static String text(CapturingResponse response) {
        assertNotNull(response.body);
        return new String(response.bytes(), StandardCharsets.UTF_8);
    }

    private static final class CapturingResponse implements Response {
        private int status = 200;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private Object body;

        @Override
        public int status() {
            return status;
        }

        @Override
        public void status(int status) {
            this.status = status;
        }

        @Override
        public String header(String name) {
            return headers.get(name);
        }

        @Override
        public void header(String name, String value) {
            headers.put(name, value);
        }

        @Override
        public Map<String, String> headers() {
            return headers;
        }

        @Override
        public void body(Object body) {
            this.body = body;
        }

        @Override
        public Object body() {
            return body;
        }

        @Override
        public boolean hasBody() {
            return body != null;
        }

        @Override
        public void redirect(String location) {
            this.status = 302;
            this.headers.put("Location", location);
        }

        byte[] bytes() {
            return body instanceof RawBody raw ? raw.content() : new byte[0];
        }
    }
}
