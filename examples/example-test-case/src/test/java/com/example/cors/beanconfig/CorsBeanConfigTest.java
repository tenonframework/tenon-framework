package com.example.cors.beanconfig;

import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.cors.CorsConfiguration;
import org.tenonframework.web.cors.CorsFilter;
import org.tenonframework.web.filter.RequestFilter;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a {@code @Bean}-declared {@link CorsConfiguration} takes precedence over the
 * {@code web.cors} section in config.yml and drives the registered {@link CorsFilter}.
 *
 * @author Tang
 */
@TenonTest
class CorsBeanConfigTest {

    private static TenonHttpServer server;
    private static HttpClient client;

    @BeforeAll
    static void startServer() {
        server = TenonHttpServer.start(CorsBeanConfigTest.class,
                "com.example.cors.beanconfig", "com.example.cors.web");
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void beanConfigurationIsBoundAndPreferred() {
        Injector injector = TenonTestContext.createInjector(CorsBeanConfigTest.class,
                "com.example.cors.beanconfig", "com.example.cors.web");
        CorsConfiguration config = injector.getInstance(CorsConfiguration.class);
        assertEquals("https://from-bean.example.com", config.getAllowedOrigins().iterator().next());
        assertTrue(config.isAllowCredentials());
        assertEquals(123L, config.getMaxAge());
    }

    @Test
    void requestFilterIsRegisteredFromSpi() {
        Injector injector = TenonTestContext.createInjector(CorsBeanConfigTest.class,
                "com.example.cors.beanconfig", "com.example.cors.web");
        List<RequestFilter> filters = new GuiceBeanFactory(injector).getBeansOfType(RequestFilter.class);
        CorsFilter corsFilter = (CorsFilter) filters.stream()
                .filter(CorsFilter.class::isInstance).findFirst().orElseThrow();
        CorsConfiguration config = corsFilter.getConfiguration();
        assertEquals("https://from-bean.example.com", config.getAllowedOrigins().iterator().next());
    }

    @Test
    void preflightUsesBeanConfiguration() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.url("/cors/ping")))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "https://from-bean.example.com")
                .header("Access-Control-Request-Method", "POST")
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(204, response.statusCode());
        assertEquals("https://from-bean.example.com",
                response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
        assertEquals("GET, POST",
                response.headers().firstValue("Access-Control-Allow-Methods").orElse(null));
        assertEquals("true",
                response.headers().firstValue("Access-Control-Allow-Credentials").orElse(null));
        assertEquals("123", response.headers().firstValue("Access-Control-Max-Age").orElse(null));
    }

    @Test
    void configFileOriginIsRejectedWhenBeanIsPresent() throws Exception {
        HttpResponse<String> response = server.get("/cors/ping",
                java.util.Map.of("Origin", "https://from-config.example.com"));
        assertEquals(200, response.statusCode());
        assertEquals(null, response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    }
}
