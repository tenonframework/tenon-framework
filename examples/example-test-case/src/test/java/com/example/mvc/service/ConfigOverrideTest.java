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
        "app.virtual-threads=true",
        "app.biz-queue-capacity=33",
        "app.biz-queue-timeout-millis=750",
        "app.shutdown.drain-timeout-seconds=9",
        "app.shutdown.force-timeout-seconds=2",
        "app.shutdown.netty-quiet-period-seconds=1",
        "app.shutdown.netty-timeout-seconds=12",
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
        assertTrue(config.isVirtualThreads());
        assertEquals(33, config.getBizQueueCapacity());
        assertEquals(750L, config.getBizQueueTimeoutMillis());
        assertEquals(2L * 1024 * 1024, config.getWeb().getMultipart().getMaxFileSize());
        assertEquals(9, config.getShutdown().getDrainTimeoutSeconds());
        assertEquals(2, config.getShutdown().getForceTimeoutSeconds());
        assertEquals(1, config.getShutdown().getNettyQuietPeriodSeconds());
        assertEquals(12, config.getShutdown().getNettyTimeoutSeconds());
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
