package com.example.staticres.beanconfig;

import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tenonframework.ioc.bind.GuiceBeanFactory;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.staticres.StaticConfiguration;
import org.tenonframework.web.staticres.StaticResourceFilter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that a {@code @Bean}-declared {@link StaticConfiguration} takes precedence over
 * {@code web.static} in config.yml, and that {@code file:} locations resolve {@code ./} against
 * the application directory.
 *
 * @author Tang
 */
@TenonTest
class StaticBeanConfigTest {

    private static TenonHttpServer server;
    private static Path distFile;

    @BeforeAll
    static void startServer() throws Exception {
        Path distDir = Paths.get(System.getProperty("java.io.tmpdir", "/tmp"), "tenon-static-dist");
        Files.createDirectories(distDir);
        distFile = distDir.resolve("from-disk.txt");
        Files.write(distFile, "hello from file location".getBytes(StandardCharsets.UTF_8));
        server = TenonHttpServer.start(StaticBeanConfigTest.class,
                "com.example.staticres.beanconfig", "com.example.staticres.web");
    }

    @AfterAll
    static void stopServer() throws Exception {
        if (server != null) {
            server.close();
        }
        if (distFile != null) {
            Files.deleteIfExists(distFile);
        }
    }

    @Test
    void beanConfigurationIsPreferred() {
        Injector injector = TenonTestContext.createInjector(StaticBeanConfigTest.class,
                "com.example.staticres.beanconfig", "com.example.staticres.web");
        List<RequestFilter> filters = new GuiceBeanFactory(injector).getBeansOfType(RequestFilter.class);
        StaticResourceFilter staticFilter = null;
        for (RequestFilter filter : filters) {
            if (filter instanceof StaticResourceFilter) {
                staticFilter = (StaticResourceFilter) filter;
                break;
            }
        }
        assertTrue(staticFilter != null, "static filter must be registered via SPI");
        StaticConfiguration config = staticFilter.getConfiguration();
        assertEquals("/files/**", config.getPathPattern());
        assertEquals(0L, config.getCacheSeconds());
        assertTrue(config.getLocations().get(0).startsWith("file:"));
    }

    @Test
    void servesFileLocationFile() throws Exception {
        HttpResponse<String> response = server.get("/files/from-disk.txt");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("hello from file location"));
        assertEquals(null, response.headers().firstValue("Cache-Control").orElse(null));
    }

    @Test
    void beanPatternOverridesConfigPattern() throws Exception {
        // config.yml maps /assets/**, but the bean replaces it with /files/**.
        HttpResponse<String> response = server.get("/assets/hello.txt");
        assertFalse(response.statusCode() == 200 && response.body().contains("hello from classpath static"));
    }
}
