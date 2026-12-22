package com.example.web.pathrule;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * HTTP test proving that the {@code pathMatcher()} rules of a {@code RequestFilter} and an
 * {@code Interceptor} are honoured through the real request pipeline.
 *
 * @author Tang
 */
@TenonTest
class PathRuleHttpTest {

    private static TenonHttpServer server;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(PathRuleHttpTest.class, "com.example.web.pathrule");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void includedPathRunsBothRules() throws Exception {
        HttpResponse<String> response = server.get("/rule/api/orders");
        assertEquals(200, response.statusCode());
        assertEquals("applied", header(response, "X-Rule-Filter"));
        assertEquals("applied", header(response, "X-Rule-Interceptor"));
    }

    @Test
    void filterExcludeSkipsOnlyTheFilter() throws Exception {
        HttpResponse<String> response = server.get("/rule/api/health");
        assertEquals(200, response.statusCode());
        assertNull(header(response, "X-Rule-Filter"));
        assertEquals("applied", header(response, "X-Rule-Interceptor"));
    }

    @Test
    void interceptorExcludeSkipsOnlyTheInterceptor() throws Exception {
        HttpResponse<String> response = server.get("/rule/api/orders/internal/audit");
        assertEquals(200, response.statusCode());
        assertEquals("applied", header(response, "X-Rule-Filter"));
        assertNull(header(response, "X-Rule-Interceptor"));
    }

    @Test
    void pathOutsideIncludesSkipsBothRules() throws Exception {
        HttpResponse<String> response = server.get("/rule/public/index");
        assertEquals(200, response.statusCode());
        assertNull(header(response, "X-Rule-Filter"));
        assertNull(header(response, "X-Rule-Interceptor"));
    }

    private static String header(HttpResponse<String> response, String name) {
        return response.headers().firstValue(name).orElse(null);
    }
}
