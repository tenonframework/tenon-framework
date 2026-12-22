package org.tenonframework.app;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.tenonframework.core.tool.SizeUtils;
import org.tenonframework.log.config.ConsoleAppenderConfig;
import org.tenonframework.log.config.FileAppenderConfig;
import org.tenonframework.log.config.LoggerConfig;
import org.tenonframework.log.config.LoggingConfig;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.config.ShutdownConfig;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.Collections;
import java.util.Map;

/**
 * Loads {@code config.yml} from the classpath and maps it to application settings.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders. Scalar
 * leaves can also be overridden implicitly by a same-name system property or environment variable,
 * using the dotted configuration path with dots and dashes normalized to underscores.</p>
 *
 * <p>Both the standard nested form and a flat form are accepted for the {@code app} section.
 * Web-layer settings such as uploads and JSON serialization are read from the {@code web}
 * section:</p>
 * <pre>
 * app:
 *   name: demo
 *   port: 8080
 *   env: dev
 *   biz-threads: 200
 *   virtual-threads: false
 *   shutdown:
 *     drain-timeout-seconds: 30
 *     force-timeout-seconds: 5
 *     netty-quiet-period-seconds: 0
 *     netty-timeout-seconds: 10
 * web:
 *   multipart:
 *     enabled: true
 *     max-file-size: 1MB
 *     max-request-size: 10MB
 *     file-size-threshold: 0
 *     location: /tmp/tenon-upload
 *   serialization:
 *     dateFormat: yyyy-MM-dd HH:mm:ss
 *     timeZone: GMT+8
 *     dateAsMillisecond: false
 *     longAsString: false
 *     boolAsInt: false
 *     nullAsWriteable: false
 *     enumAsName: false
 * </pre>
 *
 * <p>The optional {@code logging} section configures logger levels and appenders:</p>
 * <pre>
 * logging:
 *   logger:
 *     "root":
 *       level: INFO
 *     "com.example":
 *       level: DEBUG
 *   appender:
 *     console:
 *       level: INFO
 *       enable: true
 *     file:
 *       name: "logs/${app.name}"
 *       level: INFO
 *       enable: true
 *       extension: ".log"
 *       maxFileSize: "10 MB"
 *       maxHistory: "7"
 * </pre>
 *
 * @author Tang
 */
public final class ConfigLoader {

    private static final Log LOG = LogFactory.getLog(ConfigLoader.class);
    private static final String CONFIG_RESOURCE = "config.yml";
    private static final String KEY_APP = "app";
    private static final String KEY_WEB = "web";
    private static final String KEY_NAME = "name";
    private static final String KEY_PORT = "port";
    private static final String KEY_ENV = "env";
    private static final String KEY_BIZ_THREADS = "biz-threads";
    private static final String KEY_VIRTUAL_THREADS = "virtual-threads";
    private static final String KEY_SHUTDOWN = "shutdown";
    private static final String KEY_DRAIN_TIMEOUT_SECONDS = "drain-timeout-seconds";
    private static final String KEY_DRAIN_TIMEOUT_SECONDS_ALIAS = "drainTimeoutSeconds";
    private static final String KEY_FORCE_TIMEOUT_SECONDS = "force-timeout-seconds";
    private static final String KEY_FORCE_TIMEOUT_SECONDS_ALIAS = "forceTimeoutSeconds";
    private static final String KEY_NETTY_QUIET_PERIOD_SECONDS = "netty-quiet-period-seconds";
    private static final String KEY_NETTY_QUIET_PERIOD_SECONDS_ALIAS = "nettyQuietPeriodSeconds";
    private static final String KEY_NETTY_TIMEOUT_SECONDS = "netty-timeout-seconds";
    private static final String KEY_NETTY_TIMEOUT_SECONDS_ALIAS = "nettyTimeoutSeconds";
    private static final String KEY_MULTIPART = "multipart";
    private static final String KEY_SERIALIZATION = "serialization";
    private static final String KEY_DATE_FORMAT = "dateFormat";
    private static final String KEY_DATE_FORMAT_ALIAS = "date-format";
    private static final String KEY_TIME_ZONE = "timeZone";
    private static final String KEY_TIME_ZONE_ALIAS = "time-zone";
    private static final String KEY_DATE_AS_MILLISECOND = "dateAsMillisecond";
    private static final String KEY_DATE_AS_MILLISECOND_ALIAS = "date-as-millisecond";
    private static final String KEY_LONG_AS_STRING = "longAsString";
    private static final String KEY_LONG_AS_STRING_ALIAS = "long-as-string";
    private static final String KEY_BOOL_AS_INT = "boolAsInt";
    private static final String KEY_BOOL_AS_INT_ALIAS = "bool-as-int";
    private static final String KEY_NULL_STRING_AS_EMPTY = "nullStringAsEmpty";
    private static final String KEY_NULL_STRING_AS_EMPTY_ALIAS = "null-string-as-empty";
    private static final String KEY_NULL_BOOL_AS_FALSE = "nullBoolAsFalse";
    private static final String KEY_NULL_BOOL_AS_FALSE_ALIAS = "null-bool-as-false";
    private static final String KEY_NULL_NUMBER_AS_ZERO = "nullNumberAsZero";
    private static final String KEY_NULL_NUMBER_AS_ZERO_ALIAS = "null-number-as-zero";
    private static final String KEY_NULL_ARRAY_AS_EMPTY = "nullArrayAsEmpty";
    private static final String KEY_NULL_ARRAY_AS_EMPTY_ALIAS = "null-array-as-empty";
    private static final String KEY_NULL_AS_WRITEABLE = "nullAsWriteable";
    private static final String KEY_NULL_AS_WRITEABLE_ALIAS = "null-as-writeable";
    private static final String KEY_ENUM_AS_NAME = "enumAsName";
    private static final String KEY_ENUM_AS_NAME_ALIAS = "enum-as-name";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_MULTIPART_MAX_FILE_SIZE = "max-file-size";
    private static final String KEY_MULTIPART_MAX_REQUEST_SIZE = "max-request-size";
    private static final String KEY_FILE_SIZE_THRESHOLD = "file-size-threshold";
    private static final String KEY_LOCATION = "location";
    private static final String KEY_LOGGING = "logging";
    private static final String KEY_LOGGER = "logger";
    private static final String KEY_APPENDER = "appender";
    private static final String KEY_ROOT = "root";
    private static final String KEY_CONSOLE = "console";
    private static final String KEY_FILE = "file";
    private static final String KEY_LEVEL = "level";
    private static final String KEY_ENABLE = "enable";
    private static final String KEY_EXTENSION = "extension";
    private static final String KEY_MAX_FILE_SIZE = "maxFileSize";
    private static final String KEY_MAX_HISTORY = "maxHistory";

    /**
     * Prevents instantiation of this utility class.
     */
    private ConfigLoader() {
    }

    /**
     * Loads the application configuration from the {@code config.yml} classpath resource.
     * @return the resolved configuration
     */
    public static AppConfig load() {
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found on classpath; using defaults");
            return new AppConfig();
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            AppConfig config = new AppConfig();
            if (loaded instanceof Map) {
                apply(config, resolveRoot(asMap(loaded)));
            } else {
                LOG.warn("config.yml root is not a map; using defaults");
            }
            return config;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse config.yml", e);
        }
    }

    /**
     * Loads the resolved configuration map from the {@code config.yml} classpath resource.
     * The map is used as the property source for conditional bean expressions.
     * @return the resolved configuration map, never {@code null}
     */
    public static Map<String, Object> loadProperties() {
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found on classpath; using empty properties");
            return Collections.emptyMap();
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            if (loaded instanceof Map) {
                return resolveRoot(asMap(loaded));
            }
            return Collections.emptyMap();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse config.yml properties", e);
        }
    }

    /**
     * Loads the logging configuration from the {@code config.yml} classpath resource.
     * @return the resolved logging configuration, never {@code null}
     */
    public static LoggingConfig loadLogging() {
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found on classpath; using default logging settings");
            return new LoggingConfig();
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            LoggingConfig config = new LoggingConfig();
            if (loaded instanceof Map) {
                applyLogging(config, resolveRoot(asMap(loaded)));
            } else {
                LOG.warn("config.yml root is not a map; using default logging settings");
            }
            return config;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse logging settings from config.yml", e);
        }
    }

    /**
     * Opens the config resource from the context or system class loader.
     * @return the input stream, or {@code null} when the resource is absent
     */
    private static InputStream openResource() {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(CONFIG_RESOURCE) : null;
        if (in == null) {
            in = ConfigLoader.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE);
        }
        return in;
    }

    /**
     * Applies the parsed root map to the given configuration object.
     * @param config the target configuration
     * @param root the parsed root map
     */
    @SuppressWarnings("unchecked")
    private static void apply(AppConfig config, Map<?, ?> root) {
        Object appValue = root.get(KEY_APP);
        Map<?, ?> section = appValue instanceof Map ? (Map<?, ?>) appValue : root;
        config.setName(readString(section, KEY_NAME));
        config.setPort(readInt(section, KEY_PORT));
        config.setEnv(readString(section, KEY_ENV));
        int bizThreads = readInt(section, KEY_BIZ_THREADS);
        if (bizThreads > 0) {
            config.setBizThreads(bizThreads);
        }
        config.setVirtualThreads(readBoolean(section, KEY_VIRTUAL_THREADS, false));
        applyShutdown(config.getShutdown(), sectionOf(section, KEY_SHUTDOWN));
        if (!sectionOf(section, KEY_MULTIPART).isEmpty()) {
            LOG.warn("Legacy 'app.multipart' section is ignored; use 'web.multipart' instead");
        }
        applyMultipart(config.getWeb().getMultipart(),
                sectionOf(sectionOf(root, KEY_WEB), KEY_MULTIPART));
        applySerialization(config.getWeb().getSerialization(),
                sectionOf(sectionOf(root, KEY_WEB), KEY_SERIALIZATION));
    }

    /**
     * Applies the {@code app.shutdown} section of the parsed root map. Values are read with
     * their existing defaults, so a missing or invalid key leaves the default in place.
     * @param config the target shutdown configuration
     * @param section the parsed shutdown section
     */
    private static void applyShutdown(ShutdownConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        config.setDrainTimeoutSeconds(readInt(section, config.getDrainTimeoutSeconds(),
                KEY_DRAIN_TIMEOUT_SECONDS, KEY_DRAIN_TIMEOUT_SECONDS_ALIAS));
        config.setForceTimeoutSeconds(readInt(section, config.getForceTimeoutSeconds(),
                KEY_FORCE_TIMEOUT_SECONDS, KEY_FORCE_TIMEOUT_SECONDS_ALIAS));
        config.setNettyQuietPeriodSeconds(readInt(section, config.getNettyQuietPeriodSeconds(),
                KEY_NETTY_QUIET_PERIOD_SECONDS, KEY_NETTY_QUIET_PERIOD_SECONDS_ALIAS));
        config.setNettyTimeoutSeconds(readInt(section, config.getNettyTimeoutSeconds(),
                KEY_NETTY_TIMEOUT_SECONDS, KEY_NETTY_TIMEOUT_SECONDS_ALIAS));
    }

    /**
     * Applies the {@code web.serialization} section of the parsed root map.
     * @param config the target serialization configuration
     * @param section the parsed serialization section
     */
    private static void applySerialization(SerializationConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        String dateFormat = readString(section, KEY_DATE_FORMAT, KEY_DATE_FORMAT_ALIAS);
        if (dateFormat != null) {
            config.setDateFormat(dateFormat);
        }
        String timeZone = readString(section, KEY_TIME_ZONE, KEY_TIME_ZONE_ALIAS);
        if (timeZone != null) {
            config.setTimeZone(timeZone);
        }
        config.setDateAsMillisecond(readBoolean(section, config.isDateAsMillisecond(),
                KEY_DATE_AS_MILLISECOND, KEY_DATE_AS_MILLISECOND_ALIAS));
        config.setLongAsString(readBoolean(section, config.isLongAsString(),
                KEY_LONG_AS_STRING, KEY_LONG_AS_STRING_ALIAS));
        config.setBoolAsInt(readBoolean(section, config.isBoolAsInt(),
                KEY_BOOL_AS_INT, KEY_BOOL_AS_INT_ALIAS));
        config.setNullStringAsEmpty(readBoolean(section, config.isNullStringAsEmpty(),
                KEY_NULL_STRING_AS_EMPTY, KEY_NULL_STRING_AS_EMPTY_ALIAS));
        config.setNullBoolAsFalse(readBoolean(section, config.isNullBoolAsFalse(),
                KEY_NULL_BOOL_AS_FALSE, KEY_NULL_BOOL_AS_FALSE_ALIAS));
        config.setNullNumberAsZero(readBoolean(section, config.isNullNumberAsZero(),
                KEY_NULL_NUMBER_AS_ZERO, KEY_NULL_NUMBER_AS_ZERO_ALIAS));
        config.setNullArrayAsEmpty(readBoolean(section, config.isNullArrayAsEmpty(),
                KEY_NULL_ARRAY_AS_EMPTY, KEY_NULL_ARRAY_AS_EMPTY_ALIAS));
        config.setNullAsWriteable(readBoolean(section, config.isNullAsWriteable(),
                KEY_NULL_AS_WRITEABLE, KEY_NULL_AS_WRITEABLE_ALIAS));
        config.setEnumAsName(readBoolean(section, config.isEnumAsName(),
                KEY_ENUM_AS_NAME, KEY_ENUM_AS_NAME_ALIAS));
    }

    /**
     * Applies the {@code web.multipart} section of the parsed root map.
     * @param config the target multipart configuration
     * @param section the parsed multipart section
     */
    private static void applyMultipart(MultipartConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        config.setEnabled(readBoolean(section, KEY_ENABLED, config.isEnabled()));
        config.setMaxFileSize(readSize(section, KEY_MULTIPART_MAX_FILE_SIZE, config.getMaxFileSize()));
        config.setMaxRequestSize(readSize(section, KEY_MULTIPART_MAX_REQUEST_SIZE,
                config.getMaxRequestSize()));
        config.setFileSizeThreshold(readSize(section, KEY_FILE_SIZE_THRESHOLD,
                config.getFileSizeThreshold()));
        config.setLocation(readString(section, KEY_LOCATION));
    }

    /**
     * Applies the {@code logging} section of the parsed root map.
     * @param config the target logging configuration
     * @param root the parsed root map
     */
    private static void applyLogging(LoggingConfig config, Map<?, ?> root) {
        Map<?, ?> logging = sectionOf(root, KEY_LOGGING);

        Map<?, ?> loggers = sectionOf(logging, KEY_LOGGER);
        for (Map.Entry<?, ?> entry : loggers.entrySet()) {
            Object key = entry.getKey();
            if (key == null) {
                continue;
            }
            String name = String.valueOf(key).trim();
            if (name.isEmpty()) {
                continue;
            }
            Map<?, ?> values = entry.getValue() instanceof Map
                    ? (Map<?, ?>) entry.getValue() : Collections.emptyMap();
            String level = readString(values, KEY_LEVEL);
            if (KEY_ROOT.equalsIgnoreCase(name)) {
                config.setRootLevel(level != null ? level : LoggingConfig.DEFAULT_ROOT_LEVEL);
            } else {
                LoggerConfig loggerConfig = new LoggerConfig();
                loggerConfig.setLevel(level);
                config.addLogger(name, loggerConfig);
            }
        }

        Map<?, ?> appenders = sectionOf(logging, KEY_APPENDER);
        applyConsole(config.getConsole(), sectionOf(appenders, KEY_CONSOLE));
        applyFile(config.getFile(), sectionOf(appenders, KEY_FILE));
    }

    /**
     * Applies the console appender settings.
     * @param config the target console settings
     * @param section the parsed console section
     */
    private static void applyConsole(ConsoleAppenderConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        config.setEnabled(readBoolean(section, KEY_ENABLE, true));
        config.setLevel(readString(section, KEY_LEVEL));
    }

    /**
     * Applies the file appender settings.
     * @param config the target file settings
     * @param section the parsed file section
     */
    private static void applyFile(FileAppenderConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        config.setEnabled(readBoolean(section, KEY_ENABLE, true));
        config.setLevel(readString(section, KEY_LEVEL));
        config.setName(readString(section, KEY_NAME));
        config.setExtension(readString(section, KEY_EXTENSION));
        config.setMaxFileSize(readString(section, KEY_MAX_FILE_SIZE));
        config.setMaxHistory(readInt(section, KEY_MAX_HISTORY));
    }

    /**
     * Returns a nested map section, or an empty map when absent.
     * @param parent the parent map
     * @param key the section key
     * @return the section map
     */
    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    /**
     * Reads a string value from a map, checking the given keys in order.
     * @param map the source map
     * @param keys the candidate keys
     * @return the value, or {@code null} when absent
     */
    private static String readString(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    /**
     * Reads an integer value from a map.
     * @param map the source map
     * @param key the key
     * @return the parsed value, or {@code 0} when absent or invalid
     */
    private static int readInt(Map<?, ?> map, String key) {
        return readInt(map, 0, key);
    }

    /**
     * Reads an integer value from a map, checking the given keys in order.
     * @param map the source map
     * @param defaultValue the value used when absent or invalid
     * @param keys the candidate keys
     * @return the parsed value
     */
    private static int readInt(Map<?, ?> map, int defaultValue, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value == null) {
                continue;
            }
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                LOG.warn("Invalid integer for '" + key + "': " + value);
            }
        }
        return defaultValue;
    }

    /**
     * Reads a byte size from a map. Values may be plain bytes or a number followed by
     * {@code B}, {@code KB}, {@code MB} or {@code GB}.
     * @param map the source map
     * @param key the key
     * @param defaultValue the value used when absent or invalid
     * @return the parsed size in bytes
     */
    private static long readSize(Map<?, ?> map, String key, long defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            return SizeUtils.parseSize(String.valueOf(value));
        } catch (IllegalArgumentException e) {
            LOG.warn("Invalid size for '" + key + "': " + value + ", using " + defaultValue);
            return defaultValue;
        }
    }

    /**
     * Reads a boolean value from a map.
     * @param map the source map
     * @param key the key
     * @param defaultValue the value used when absent or invalid
     * @return the parsed value
     */
    private static boolean readBoolean(Map<?, ?> map, String key, boolean defaultValue) {
        return readBoolean(map, defaultValue, key);
    }

    /**
     * Reads a boolean value from a map, checking the given keys in order.
     * @param map the source map
     * @param defaultValue the value used when absent or invalid
     * @param keys the candidate keys
     * @return the parsed value
     */
    private static boolean readBoolean(Map<?, ?> map, boolean defaultValue, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value == null) {
                continue;
            }
            if (value instanceof Boolean) {
                return (Boolean) value;
            }
            String text = String.valueOf(value).trim();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
            LOG.warn("Invalid boolean for '" + key + "': " + value);
        }
        return defaultValue;
    }

    /**
     * Applies same-name external overrides and resolves placeholders in the parsed root map.
     * @param root the parsed root map
     * @return a new root map with resolved values
     */
    private static Map<String, Object> resolveRoot(Map<?, ?> root) {
        return PlaceholderResolver.resolveConfig(root);
    }

    /**
     * Casts an object to a generic map.
     * @param value the object
     * @return the map view
     */
    @SuppressWarnings("unchecked")
    private static Map<?, ?> asMap(Object value) {
        return (Map<?, ?>) value;
    }
}
