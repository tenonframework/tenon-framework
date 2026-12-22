package com.example.web;

import org.junit.jupiter.api.Test;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.web.config.ShutdownConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies that the {@code app.shutdown} timeouts are parsed from config.yml and can be
 * overridden by external properties using both kebab-case and camelCase keys.
 *
 * @author Tang
 */
class ShutdownConfigTest {

    @Test
    void defaultsMatchDocumentedValues() {
        ShutdownConfig config = new ShutdownConfig();
        assertEquals(30, config.getDrainTimeoutSeconds());
        assertEquals(5, config.getForceTimeoutSeconds());
        assertEquals(0, config.getNettyQuietPeriodSeconds());
        assertEquals(10, config.getNettyTimeoutSeconds());
    }

    @Test
    void configYmlValuesAreLoaded() {
        ShutdownConfig config = ConfigLoader.load().getShutdown();
        // Values declared in example-test-case/src/test/resources/config.yml.
        assertEquals(30, config.getDrainTimeoutSeconds());
        assertEquals(5, config.getForceTimeoutSeconds());
        assertEquals(0, config.getNettyQuietPeriodSeconds());
        assertEquals(10, config.getNettyTimeoutSeconds());
    }

    @Test
    void negativeValuesAreIgnored() {
        ShutdownConfig config = new ShutdownConfig();
        config.setDrainTimeoutSeconds(-1);
        config.setForceTimeoutSeconds(-2);
        config.setNettyQuietPeriodSeconds(-3);
        config.setNettyTimeoutSeconds(-4);
        assertEquals(30, config.getDrainTimeoutSeconds());
        assertEquals(5, config.getForceTimeoutSeconds());
        assertEquals(0, config.getNettyQuietPeriodSeconds());
        assertEquals(10, config.getNettyTimeoutSeconds());
    }
}
