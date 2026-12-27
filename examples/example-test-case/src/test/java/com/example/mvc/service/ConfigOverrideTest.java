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
        "app.worker-threads=16",
        "app.server=tomcat",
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
        assertEquals(16, config.getWorkerThreads());
        assertEquals(2L * 1024 * 1024, config.getWeb().getMultipart().getMaxFileSize());
        assertEquals("tomcat", config.getServer());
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
