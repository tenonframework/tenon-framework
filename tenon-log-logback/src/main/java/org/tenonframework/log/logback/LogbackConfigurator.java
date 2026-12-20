package org.tenonframework.log.logback;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.filter.ThresholdFilter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.util.FileSize;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.tenonframework.log.config.AppenderConfig;
import org.tenonframework.log.config.FileAppenderConfig;
import org.tenonframework.log.config.LoggerConfig;
import org.tenonframework.log.config.LoggingConfig;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Applies {@link LoggingConfig} to the Logback logger context at runtime.
 *
 * <p>The configurator replaces any existing Logback configuration, creates the enabled
 * appenders, applies the root level and configures the levels of named loggers. It is
 * intended to be called once during application bootstrap, before business logging.</p>
 *
 * @author Tang
 */
public final class LogbackConfigurator {

    /**
     * Default pattern used by both console and file appenders.
     */
    public static final String DEFAULT_PATTERN =
            "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n";

    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(LogbackConfigurator.class);

    /**
     * Prevents instantiation of this utility class.
     */
    private LogbackConfigurator() {
    }

    /**
     * Applies the given configuration without placeholder values.
     * @param config the logging configuration
     */
    public static void configure(LoggingConfig config) {
        configure(config, Collections.emptyMap());
    }

    /**
     * Applies the given configuration and exposes the supplied values as placeholders.
     * @param config the logging configuration
     * @param properties placeholder values, for example {@code app.name}
     */
    public static void configure(LoggingConfig config, Map<String, String> properties) {
        if (config == null) {
            return;
        }
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (!(factory instanceof LoggerContext)) {
            LOG.warn("Logback is not the active SLF4J binding; logging configuration is skipped");
            return;
        }
        LoggerContext context = (LoggerContext) factory;
        context.reset();
        if (properties != null) {
            properties.forEach(context::putProperty);
        }

        Logger root = context.getLogger(Logger.ROOT_LOGGER_NAME);
        root.detachAndStopAllAppenders();

        List<Appender<ILoggingEvent>> appenders = new ArrayList<>();
        if (config.getConsole().isEnabled()) {
            appenders.add(createConsoleAppender(context, config.getConsole()));
        }
        if (config.getFile().isEnabled()) {
            Appender<ILoggingEvent> fileAppender = createFileAppender(context, config.getFile(), properties);
            if (fileAppender != null) {
                appenders.add(fileAppender);
            }
        }
        for (Appender<ILoggingEvent> appender : appenders) {
            root.addAppender(appender);
        }

        root.setLevel(toLevel(config.getRootLevel(), Level.INFO));
        for (Map.Entry<String, LoggerConfig> entry : config.getLoggers().entrySet()) {
            String name = entry.getKey();
            if (Logger.ROOT_LOGGER_NAME.equalsIgnoreCase(name)) {
                continue;
            }
            Level level = toLevel(entry.getValue().getLevel(), null);
            context.getLogger(name).setLevel(level);
        }
    }

    /**
     * Creates and starts a console appender.
     * @param context the logger context
     * @param config the console settings
     * @return the started appender
     */
    private static Appender<ILoggingEvent> createConsoleAppender(LoggerContext context, AppenderConfig config) {
        ConsoleAppender<ILoggingEvent> appender = new ConsoleAppender<>();
        appender.setContext(context);
        appender.setName("CONSOLE");
        appender.setTarget("System.out");
        appender.setEncoder(createEncoder(context));
        appender.addFilter(createThresholdFilter(context, config.getLevel()));
        appender.start();
        return appender;
    }

    /**
     * Creates and starts a size and time based rolling file appender.
     * @param context the logger context
     * @param config the file settings
     * @param properties placeholder values used in the file name
     * @return the started appender, or {@code null} when the file cannot be prepared
     */
    private static Appender<ILoggingEvent> createFileAppender(LoggerContext context, FileAppenderConfig config,
                                                             Map<String, String> properties) {
        String baseName = resolve(config.getName(), properties);
        String fileName = baseName + config.getExtension();
        try {
            File parent = new File(fileName).getParentFile();
            if (parent != null) {
                Files.createDirectories(Paths.get(parent.getPath()));
            }
        } catch (Exception e) {
            LOG.warn("Failed to create log directory for " + fileName, e);
            return null;
        }

        RollingFileAppender<ILoggingEvent> appender = new RollingFileAppender<>();
        appender.setContext(context);
        appender.setName("FILE");
        appender.setFile(fileName);
        appender.setEncoder(createEncoder(context));
        appender.addFilter(createThresholdFilter(context, config.getLevel()));

        SizeAndTimeBasedRollingPolicy<ILoggingEvent> policy = new SizeAndTimeBasedRollingPolicy<>();
        policy.setContext(context);
        policy.setParent(appender);
        policy.setFileNamePattern(baseName + ".%d{yyyy-MM-dd}.%i" + config.getExtension());
        policy.setMaxFileSize(FileSize.valueOf(config.getMaxFileSize()));
        policy.setMaxHistory(config.getMaxHistory());
        policy.start();
        appender.setRollingPolicy(policy);
        appender.start();
        return appender;
    }

    /**
     * Creates a pattern encoder using the default Tenon layout.
     * @param context the logger context
     * @return the started encoder
     */
    private static PatternLayoutEncoder createEncoder(LoggerContext context) {
        PatternLayoutEncoder encoder = new PatternLayoutEncoder();
        encoder.setContext(context);
        encoder.setPattern(DEFAULT_PATTERN);
        encoder.start();
        return encoder;
    }

    /**
     * Creates a threshold filter for the given level.
     * @param context the logger context
     * @param levelName the level name
     * @return the started filter
     */
    private static ThresholdFilter createThresholdFilter(LoggerContext context, String levelName) {
        ThresholdFilter filter = new ThresholdFilter();
        filter.setContext(context);
        filter.setLevel(toLevel(levelName, Level.TRACE).levelStr);
        filter.start();
        return filter;
    }

    /**
     * Resolves {@code ${key}} placeholders from the supplied properties.
     * @param value the source text
     * @param properties the placeholder values
     * @return the resolved text
     */
    private static String resolve(String value, Map<String, String> properties) {
        if (value == null || properties == null || properties.isEmpty()) {
            return value;
        }
        String result = value;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    /**
     * Converts a level name to a Logback level.
     * @param name the level name
     * @param fallback the level used when the name is absent or invalid
     * @return the resolved level, or {@code null} when the fallback is {@code null}
     */
    private static Level toLevel(String name, Level fallback) {
        if (name == null || name.trim().isEmpty()) {
            return fallback;
        }
        Level level = Level.toLevel(name.trim(), null);
        return level == null ? fallback : level;
    }
}
