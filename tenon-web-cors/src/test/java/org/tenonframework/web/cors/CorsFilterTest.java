package org.tenonframework.web.cors;

import org.junit.jupiter.api.Test;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for CORS credential and wildcard origin handling.
 *
 * @author Tang
 */
class CorsFilterTest {

    @Test
    void rejectsWildcardOriginsWhenCredentialsAreEnabled() {
        CorsConfiguration config = new CorsConfiguration();
        assertThrows(IllegalArgumentException.class, () -> config.setAllowCredentials(true));

        CorsConfiguration configured = new CorsConfiguration()
                .setAllowedOrigins("https://good.example")
                .setAllowCredentials(true);
        assertThrows(IllegalArgumentException.class, () -> configured.setAllowedOrigins("*"));
        assertThrows(IllegalArgumentException.class,
                () -> new CorsFilter(new CorsConfiguration()
                        .setAllowedOrigins("https://good.example/*")
                        .setAllowCredentials(true)));
    }

    @Test
    void neverEchoesArbitraryOriginWithCredentials() {
        CorsConfiguration config = new CorsConfiguration()
                .setAllowedOrigins("https://good.example")
                .setAllowCredentials(true);
        CorsFilter filter = new CorsFilter(config);

        CapturingResponse evil = new CapturingResponse();
        assertTrue(filter.filter(context("https://evil.example", "GET", evil)));
        assertNull(evil.headers.get("Access-Control-Allow-Origin"));
        assertNull(evil.headers.get("Access-Control-Allow-Credentials"));

        CapturingResponse good = new CapturingResponse();
        assertTrue(filter.filter(context("https://good.example", "GET", good)));
        assertEquals("https://good.example", good.headers.get("Access-Control-Allow-Origin"));
        assertEquals("true", good.headers.get("Access-Control-Allow-Credentials"));
        assertTrue(good.headers.get("Vary").contains("Origin"));
    }

    @Test
    void keepsWildcardOriginWithoutCredentials() {
        CorsFilter filter = new CorsFilter(new CorsConfiguration());
        CapturingResponse response = new CapturingResponse();
        assertTrue(filter.filter(context("https://any.example", "GET", response)));
        assertEquals("*", response.headers.get("Access-Control-Allow-Origin"));
        assertNull(response.headers.get("Access-Control-Allow-Credentials"));
    }

    @Test
    void rejectsCredentialConfigurationFromYamlWithoutExplicitOrigins() {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("allow-credentials", true);
        Map<String, Object> root = Collections.singletonMap("web",
                Collections.singletonMap("cors", section));
        assertThrows(IllegalStateException.class, () -> CorsConfigLoader.load(root));
    }

    private static Context context(String origin, String method, Response response) {
        Map<String, String> headers = Collections.singletonMap("Origin", origin);
        Request request = (Request) Proxy.newProxyInstance(Request.class.getClassLoader(),
                new Class<?>[]{Request.class}, (proxy, m, args) -> switch (m.getName()) {
                    case "path" -> "/api/data";
                    case "method" -> method;
                    case "header" -> "Origin".equals(args[0]) ? origin : null;
                    case "headers" -> headers;
                    default -> null;
                });
        return new Context() {
            @Override
            public Request request() {
                return request;
            }

            @Override
            public Response response() {
                return response;
            }
        };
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
    }
}
