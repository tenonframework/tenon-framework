package com.example.mvc.service;

import com.google.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.app.AppConfig;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.TenonTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that {@code @TenonTest(properties = ...)} overrides values loaded from config.yml.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.mvc.service", properties = {
        "app.name=test-app",
        "app.port=19090",
        "server.undertow.io-threads=4",
        "server.undertow.worker-threads=12",
        "server.undertow.buffer-size=24KB",
        "server.tomcat.max-threads=18",
        "server.tomcat.min-spare-threads=3",
        "server.tomcat.connection-timeout=12000",
        "server.tomcat.keep-alive-timeout=22000",
        "server.tomcat.processor-cache=128",
        "web.multipart.max-file-size=2MB"
})
@ExtendWith(TenonExtension.class)
class ConfigOverrideTest {

    @Inject
    private AppConfig config;

    @Test
    void injectedConfigUsesOverrides() {
        assertEquals("test-app", config.getName());
        assertEquals(19090, config.getPort());
        assertEquals(2L * 1024 * 1024, config.getWeb().getMultipart().getMaxFileSize());
        assertEquals(4, config.getServerConfig().getUndertow().getIoThreads());
        assertEquals(12, config.getServerConfig().getUndertow().getWorkerThreads());
        assertEquals(24 * 1024, config.getServerConfig().getUndertow().getBufferSize());
        assertEquals(18, config.getServerConfig().getTomcat().getMaxThreads());
        assertEquals(3, config.getServerConfig().getTomcat().getMinSpareThreads());
        assertEquals(12000, config.getServerConfig().getTomcat().getConnectionTimeout());
        assertEquals(22000, config.getServerConfig().getTomcat().getKeepAliveTimeout());
        assertEquals(128, config.getServerConfig().getTomcat().getProcessorCache());
    }

    @Test
    void configLoaderAlsoSeeOverrides() {
        assertEquals("test-app", ConfigLoader.load().getName());
        assertEquals("test-app", PlaceholderResolver.getOverrideProperties().get("app.name"));
    }

    @Test
    void placeholdersUseOverriddenValues() {
        assertEquals("logs/test-app", ConfigLoader.loadLogging().getFile().getName());
    }
}
