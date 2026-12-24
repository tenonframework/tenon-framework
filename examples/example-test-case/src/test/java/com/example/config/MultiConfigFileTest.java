package com.example.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.web.cors.CorsConfigLoader;
import org.tenonframework.web.staticres.StaticConfigLoader;
import org.tenonframework.web.websocket.WebSocketConfigLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies external {@code config.path} selection, {@code app.env} profile loading, deep merge
 * and strict failure when a declared profile file is missing.
 *
 * @author Tang
 */
class MultiConfigFileTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void resetExternalSources() {
        PlaceholderResolver.setCommandLineArguments(new String[0]);
        System.clearProperty(ConfigResources.CONFIG_PATH_KEY);
        System.clearProperty("app.env");
        System.clearProperty("APP_NAME");
    }

    @Test
    void externalConfigFileWithCliArgumentLoadsAndDeepMergesProfile() throws Exception {
        Path config = write("config.yml",
                "app:\n"
                        + "  name: base-app\n"
                        + "  port: 8080\n"
                        + "  env: dev\n"
                        + "web:\n"
                        + "  cors:\n"
                        + "    enabled: true\n"
                        + "    allowed-origins: [https://base.example.com]\n"
                        + "    max-age: 100\n"
                        + "  static:\n"
                        + "    enabled: true\n"
                        + "    cache-seconds: 60\n"
                        + "  websocket:\n"
                        + "    enabled: true\n"
                        + "    path: /ws\n");
        write("config-dev.yml",
                "app:\n"
                        + "  name: dev-app\n"
                        + "  port: 9090\n"
                        + "web:\n"
                        + "  cors:\n"
                        + "    enabled: false\n"
                        + "    allowed-origins: [https://dev.example.com]\n"
                        + "  static:\n"
                        + "    cache-seconds: 0\n"
                        + "  websocket:\n"
                        + "    path: /socket\n");

        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});

        assertEquals(config.toString(), ConfigResources.externalConfigFile());
        Map<String, Object> root = ConfigResources.load();
        assertEquals("dev-app", section(root, "app").get("name"));
        assertEquals(9090, section(root, "app").get("port"));
        // Unmentioned nested keys survive the deep merge.
        assertEquals(100, section(section(root, "web"), "cors").get("max-age"));
        assertEquals("dev-app", ConfigLoader.load().getName());
        assertEquals(9090, ConfigLoader.load().getPort());
        assertFalse(CorsConfigLoader.load().isEnabled());
        assertEquals("https://dev.example.com",
                CorsConfigLoader.load().getAllowedOrigins().iterator().next());
        assertEquals(0, StaticConfigLoader.load().getCacheSeconds());
        assertEquals("/socket", WebSocketConfigLoader.load().getPath());
    }

    @Test
    void jvmSystemPropertyAndDashDFormSelectExternalFile() throws Exception {
        Path config = write("custom.yml",
                "app:\n  name: jvm-app\n  port: 7070\n");
        System.setProperty(ConfigResources.CONFIG_PATH_KEY, config.toString());
        assertEquals(config.toString(), ConfigResources.externalConfigFile());
        assertEquals("jvm-app", ConfigLoader.load().getName());

        System.clearProperty(ConfigResources.CONFIG_PATH_KEY);
        PlaceholderResolver.setCommandLineArguments(
                new String[]{"-Dconfig.path", config.toString()});
        assertEquals(config.toString(), ConfigResources.externalConfigFile());
        assertEquals(7070, ConfigLoader.load().getPort());
    }

    @Test
    void missingProfileFileFailsStartup() throws Exception {
        Path config = write("config.yml", "app:\n  name: base\n  env: prod\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ConfigLoader.load());
        assertTrue(error.getMessage().contains("config-prod.yml"), error.getMessage());
        assertTrue(error.getMessage().contains("app.env='prod'"), error.getMessage());
        assertThrows(IllegalStateException.class, () -> CorsConfigLoader.load());
    }

    @Test
    void missingExternalConfigFileFails() {
        Path missing = tempDir.resolve("does-not-exist.yml");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + missing});

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ConfigResources.load());
        assertTrue(error.getMessage().contains(missing.toString()), error.getMessage());
    }

    @Test
    void externalEnvOverrideSelectsMatchingProfileFile() throws Exception {
        Path config = write("config.yml", "app:\n  name: base\n  env: dev\n");
        write("config-dev.yml", "app:\n  name: from-dev\n");
        write("config-prod.yml", "app:\n  name: from-prod\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{
                "--config.path=" + config, "--app.env=prod"});

        assertEquals("prod", ConfigResources.resolveEnv(Map.of("app", Map.of("env", "dev"))));
        assertEquals("from-prod", ConfigLoader.load().getName());
    }

    @Test
    void flatEnvFormAndAlreadyProfileSpecificFileAreSupported() throws Exception {
        Path profile = write("config-dev.yml", "env: dev\napp:\n  name: flat-dev\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + profile});
        assertEquals("flat-dev", ConfigLoader.load().getName());
        assertEquals("dev", ConfigResources.resolveEnv(Map.of("env", "dev")));
    }

    @Test
    void profileValuesRespectPlaceholdersAndExternalOverrides() throws Exception {
        Path config = write("config.yml",
                "app:\n  name: base\n  env: dev\n  port: 8080\n");
        write("config-dev.yml",
                "app:\n  name: '${APP_NAME:default-dev}'\n  port: 9090\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});
        assertEquals("default-dev", ConfigLoader.load().getName());

        System.setProperty("APP_NAME", "override-dev");
        assertEquals("override-dev", ConfigLoader.load().getName());
        assertEquals(9090, ConfigLoader.load().getPort());
    }

    @Test
    void mergeUtilityReplacesListsAndPreservesBaseMaps() {
        Map<String, Object> base = Map.of(
                "app", Map.of("name", "base", "port", 8080),
                "list", java.util.List.of("a", "b"));
        Map<String, Object> override = Map.of(
                "app", Map.of("name", "dev"),
                "list", java.util.List.of("c"));
        Map<String, Object> merged = ConfigResources.merge(base, override);
        assertEquals(Map.of("name", "dev", "port", 8080), merged.get("app"));
        assertEquals(java.util.List.of("c"), merged.get("list"));
        assertEquals("base", section(base, "app").get("name"));
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        assertTrue(value instanceof Map, "Expected map for key '" + key + "'");
        return (Map<String, Object>) value;
    }
}
