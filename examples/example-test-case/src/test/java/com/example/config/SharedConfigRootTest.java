package com.example.config;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.data.mybatis.config.DataConfigLoader;
import org.tenonframework.rpc.config.RpcConfigLoader;
import org.tenonframework.rpc.grpc.config.GrpcConfigLoader;
import org.tenonframework.web.cors.CorsConfigLoader;
import org.tenonframework.web.i18n.I18nConfigLoader;
import org.tenonframework.web.staticres.StaticConfigLoader;
import org.tenonframework.web.shiro.ShiroConfigLoader;
import org.tenonframework.web.validator.ValidatorConfigLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that all optional module loaders reuse the application's shared configuration root
 * instead of re-parsing the YAML sources, while {@link ConfigResources#load()} remains a fresh
 * read so external overrides keep working.
 *
 * @author Tang
 */
class SharedConfigRootTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void reset() {
        PlaceholderResolver.setCommandLineArguments(new String[0]);
        System.clearProperty(ConfigResources.CONFIG_PATH_KEY);
        System.clearProperty("app.env");
        ConfigResources.clear();
    }

    @Test
    void allModuleLoadersReuseInstalledConfigurationRoot() throws IOException {
        Path config = write("config.yml",
                "app:\n"
                        + "  name: shared-root-app\n"
                        + "  port: 8080\n"
                        + "  env: dev\n"
                        + "web:\n"
                        + "  cors:\n"
                        + "    enabled: true\n"
                        + "    max-age: 120\n"
                        + "  static:\n"
                        + "    cache-seconds: 30\n"
                        + "  i18n:\n"
                        + "    default-locale: zh-CN\n"
                        + "  validator:\n"
                        + "    fail-fast: true\n"
                        + "  security:\n"
                        + "    shiro:\n"
                        + "      enabled: true\n"
                        + "datasource:\n"
                        + "  db1:\n"
                        + "    main: true\n"
                        + "    driver: org.h2.Driver\n"
                        + "    url: jdbc:h2:mem:shared\n"
                        + "rpc:\n"
                        + "  timeout-millis: 4321\n"
                        + "  grpc:\n"
                        + "    server-port: 50123\n");
        write("config-dev.yml", "app:\n  port: 9090\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});

        Logger logger = (Logger) LoggerFactory.getLogger(ConfigResources.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            Map<String, Object> root = ConfigResources.load();
            Map<String, Object> previous = ConfigResources.install(root);
            try {
                assertEquals(1, countLoadEvents(appender));
                assertEquals(root, ConfigResources.activeRoot());

                assertEquals("shared-root-app", ConfigLoader.load().getName());
                assertEquals(9090, ConfigLoader.load().getPort());
                assertEquals(120, CorsConfigLoader.load().getMaxAge());
                assertEquals(30, StaticConfigLoader.load().getCacheSeconds());
                assertEquals(Locale.SIMPLIFIED_CHINESE, I18nConfigLoader.load().getDefaultLocale());
                assertTrue(ValidatorConfigLoader.load().isFailFast());
                assertTrue(ShiroConfigLoader.load().isEnabled());
                assertEquals("jdbc:h2:mem:shared", DataConfigLoader.load().getPrimary().getUrl());
                assertEquals(4321, RpcConfigLoader.load().getTimeoutMillis());
                assertEquals(50123, GrpcConfigLoader.load().getServerPort());

                assertEquals("shared-root-app", ConfigLoader.load(root).getName());
                assertEquals(120, CorsConfigLoader.load(root).getMaxAge());
                assertEquals(1, countLoadEvents(appender),
                        "Shared root must be reused by all module loaders without re-parsing sources");
            } finally {
                ConfigResources.restore(previous);
            }

            // Restoring the previous scope proves this is not a global static cache.
            CorsConfigLoader.load();
            assertEquals(2, countLoadEvents(appender),
                    "After restoring the scope, loaders must fall back to reading sources again");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void withRootInstallsTemporaryRootAndRestoresPreviousScope() throws IOException {
        Path config = write("config.yml", "app:\n  name: external-app\n  port: 8080\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});

        Map<String, Object> tempRoot = Map.of("app", Map.of("name", "temporary-app"));
        String temporary = ConfigResources.withRoot(tempRoot, () -> ConfigLoader.load().getName());
        assertEquals("temporary-app", temporary);
        assertEquals("external-app", ConfigLoader.load().getName());
        assertTrue(ConfigResources.withRoot(Map.of(), () -> ConfigResources.activeRoot().isEmpty()));
    }

    private static int countLoadEvents(ListAppender<ILoggingEvent> appender) {
        return (int) appender.list.stream()
                .filter(event -> event.getFormattedMessage().contains("Loaded configuration sources"))
                .count();
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
