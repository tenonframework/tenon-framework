package com.example.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.tenonframework.app.App;
import org.tenonframework.app.ConfigLoader;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.log.config.LoggingConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that startup resolves application, property and logging configuration from a single
 * load of the configuration sources, so the source-load event is logged exactly once.
 *
 * @author Tang
 */
class StartupConfigLoadTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void resetExternalSources() {
        PlaceholderResolver.setCommandLineArguments(new String[0]);
        System.clearProperty(ConfigResources.CONFIG_PATH_KEY);
        System.clearProperty("app.env");
    }

    @Test
    void resolveStartupConfigLoadsConfigurationSourcesOnlyOnce() throws IOException {
        Path config = write("config.yml",
                "app:\n"
                        + "  name: single-load-app\n"
                        + "  port: 8080\n"
                        + "  env: dev\n"
                        + "logging:\n"
                        + "  logger:\n"
                        + "    root:\n"
                        + "      level: WARN\n");
        write("config-dev.yml", "app:\n  port: 9090\n");
        PlaceholderResolver.setCommandLineArguments(new String[]{"--config.path=" + config});

        Logger logger = (Logger) LoggerFactory.getLogger(ConfigResources.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            App.StartupConfig startup = App.resolveStartupConfig();
            assertEquals("single-load-app", startup.config().getName());
            assertEquals(9090, startup.config().getPort());
            assertEquals("WARN", startup.loggingConfig().getRootLevel());
            assertEquals("single-load-app",
                    ((Map<?, ?>) startup.properties().get("app")).get("name"));

            assertEquals(1, countLoadEvents(appender),
                    "Configuration sources should be loaded once at startup");
            assertEquals(Level.INFO, loadEvents(appender).get(0).getLevel());
            assertTrue(loadEvents(appender).get(0).getFormattedMessage().contains("config-dev.yml"));

            // An explicit second load does emit an event; the ConfigLoader overloads must not.
            Map<String, Object> root = ConfigResources.load();
            assertEquals(2, countLoadEvents(appender));
            assertEquals("single-load-app", ConfigLoader.load(root).getName());
            assertEquals("single-load-app",
                    ((Map<?, ?>) ConfigLoader.loadProperties(root).get("app")).get("name"));
            LoggingConfig logging = ConfigLoader.loadLogging(root);
            assertEquals("WARN", logging.getRootLevel());
            assertEquals(2, countLoadEvents(appender),
                    "ConfigLoader overloads must not reload configuration sources");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    private static List<ILoggingEvent> loadEvents(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream()
                .filter(event -> event.getFormattedMessage().contains("Loaded configuration sources"))
                .toList();
    }

    private static int countLoadEvents(ListAppender<ILoggingEvent> appender) {
        return loadEvents(appender).size();
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
