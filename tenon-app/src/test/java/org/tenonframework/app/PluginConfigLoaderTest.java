package org.tenonframework.app;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the {@code tenon.plugin} configuration section.
 *
 * @author Tang
 */
class PluginConfigLoaderTest {

    @Test
    void defaultsApplyWhenSectionIsAbsent() {
        PluginConfig config = ConfigLoader.load(Map.of("app", Map.of("name", "demo")))
                .getPlugin();
        assertTrue(config.isEnabled());
        assertEquals("plugins", config.getDirectory());
        assertTrue(config.isAutoStart());
        assertEquals(10_000L, config.getUnloadTimeoutMillis());
        assertTrue(config.getChildFirstPackages().isEmpty());
    }

    @Test
    void parsesTenonPluginSection() {
        Map<String, Object> root = Map.of(
                "app", Map.of("name", "demo"),
                "tenon", Map.of("plugin", Map.of(
                        "enabled", false,
                        "dir", "runtime/plugins",
                        "auto-start", false,
                        "unload-timeout", 2500,
                        "child-first-packages", List.of("com.acme.plugin", "org.acme.lib"))));
        PluginConfig config = ConfigLoader.load(root).getPlugin();
        assertFalse(config.isEnabled());
        assertEquals("runtime/plugins", config.getDirectory());
        assertFalse(config.isAutoStart());
        assertEquals(2500L, config.getUnloadTimeoutMillis());
        assertEquals(List.of("com.acme.plugin", "org.acme.lib"), config.getChildFirstPackages());
    }

    @Test
    void acceptsAliasesAndCommaSeparatedPackages() {
        Map<String, Object> root = Map.of(
                "tenon", Map.of("plugin", Map.of(
                        "autoStart", false,
                        "unloadTimeoutMillis", 500,
                        "childFirstPackages", "com.acme.plugin, org.acme.lib")));
        PluginConfig config = ConfigLoader.load(root).getPlugin();
        assertFalse(config.isAutoStart());
        assertEquals(500L, config.getUnloadTimeoutMillis());
        assertEquals(List.of("com.acme.plugin", "org.acme.lib"), config.getChildFirstPackages());
    }
}
