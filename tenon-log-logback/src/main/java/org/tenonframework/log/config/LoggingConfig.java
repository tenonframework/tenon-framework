package org.tenonframework.log.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Logging settings resolved from the {@code logging} section of {@code config.yml}.
 *
 * @author Tang
 */
public final class LoggingConfig {

    /**
     * Default level applied to the root logger.
     */
    public static final String DEFAULT_ROOT_LEVEL = "INFO";

    private String rootLevel = DEFAULT_ROOT_LEVEL;
    private final Map<String, LoggerConfig> loggers = new LinkedHashMap<>();
    private final ConsoleAppenderConfig console = new ConsoleAppenderConfig();
    private final FileAppenderConfig file = new FileAppenderConfig();

    /**
     * Returns the level applied to the root logger.
     * @return the level name
     */
    public String getRootLevel() {
        return rootLevel;
    }

    /**
     * Sets the level applied to the root logger.
     * @param rootLevel the level name
     */
    public void setRootLevel(String rootLevel) {
        if (rootLevel != null && !rootLevel.trim().isEmpty()) {
            this.rootLevel = rootLevel.trim();
        }
    }

    /**
     * Adds or replaces the settings of a named logger.
     * @param name the logger name
     * @param config the logger settings
     */
    public void addLogger(String name, LoggerConfig config) {
        if (name != null && !name.trim().isEmpty() && config != null) {
            loggers.put(name.trim(), config);
        }
    }

    /**
     * Returns the named logger settings.
     * @return an unmodifiable view of the logger settings
     */
    public Map<String, LoggerConfig> getLoggers() {
        return Collections.unmodifiableMap(loggers);
    }

    /**
     * Returns the console appender settings.
     * @return the console settings
     */
    public ConsoleAppenderConfig getConsole() {
        return console;
    }

    /**
     * Returns the file appender settings.
     * @return the file settings
     */
    public FileAppenderConfig getFile() {
        return file;
    }
}
