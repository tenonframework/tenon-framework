package org.tenonframework.data.mybatis.config;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Loads named datasource settings and their nested MyBatis settings from {@code config.yml}.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders. Scalar
 * leaves can also be overridden implicitly by a same-name system property or environment variable,
 * using the dotted configuration path with dots and dashes normalized to underscores.</p>
 *
 * <p>The preferred root-level form is:</p>
 * <pre>
 * datasource:
 *   db1:
 *     main: true
 *     driver: org.h2.Driver
 *     url: jdbc:h2:mem:tenon
 *     username: sa
 *     password: ""
 *     pool-name: tenon-db1
 *     maximum-pool-size: 10
 *     minimum-idle: 2
 *     mybatis:
 *       enabled: true
 *       map-underscore-to-camel-case: true
 *       mapper-packages:
 *         - com.example.mapper
 *   db2:
 *     driver: org.h2.Driver
 *     url: jdbc:h2:mem:tenon2
 *     mybatis:
 *       enabled: true
 *       mapper-packages:
 *         - com.example.mapper2
 * </pre>
 *
 * <p>The entry marked {@code main: true} is the primary datasource. When no entry is marked,
 * the first active entry is used.</p>
 *
 * @author Tang
 */
public final class DataConfigLoader {

    private static final Log LOG = LogFactory.getLog(DataConfigLoader.class);
    private static final String CONFIG_RESOURCE = "config.yml";
    private static final String KEY_DATASOURCE = "datasource";
    private static final String KEY_MYBATIS = "mybatis";
    private static final String KEY_MAIN = "main";
    private static final String KEY_URL = "url";

    private DataConfigLoader() {
    }

    /**
     * Loads data configuration from the classpath.
     * @return the resolved configuration
     */
    public static DataConfig load() {
        DataConfig config = new DataConfig();
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found; MyBatis integration will remain inactive");
            return config;
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            if (loaded instanceof Map) {
                Map<?, ?> root = resolveRoot(asMap(loaded));
                applyDataSources(config, sectionOf(root, KEY_DATASOURCE));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse data settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies all named datasource entries in declaration order.
     */
    private static void applyDataSources(DataConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            LOG.warn("No root-level 'datasource' section found; MyBatis integration will remain inactive");
            return;
        }
        if (section.containsKey(KEY_URL)) {
            LOG.warn("Single datasource form detected under 'datasource'; "
                    + "use named entries such as datasource.primary");
            DataSourceConfig source = new DataSourceConfig();
            source.setName("primary");
            applyDataSource(source, section);
            applyMyBatis(source.getMyBatis(), sectionOf(section, KEY_MYBATIS));
            config.getDataSources().put(source.getName(), source);
            return;
        }
        for (Map.Entry<?, ?> entry : section.entrySet()) {
            String name = entry.getKey() == null ? null : String.valueOf(entry.getKey()).trim();
            if (name == null || name.isEmpty()) {
                LOG.warn("Skip datasource entry with an empty name");
                continue;
            }
            if (!(entry.getValue() instanceof Map)) {
                LOG.warn("Skip datasource '" + name + "': expected a map of settings");
                continue;
            }
            DataSourceConfig source = new DataSourceConfig();
            source.setName(name);
            Map<?, ?> values = asMap(entry.getValue());
            applyDataSource(source, values);
            applyMyBatis(source.getMyBatis(), sectionOf(values, KEY_MYBATIS));
            config.getDataSources().put(name, source);
        }
        int mains = 0;
        for (DataSourceConfig source : config.getDataSources().values()) {
            if (source.isMain()) {
                mains++;
            }
        }
        if (mains > 1) {
            LOG.warn("Multiple datasources are marked main; the first one will be used");
        }
        if (config.getDataSources().isEmpty()) {
            LOG.warn("No valid datasource entries found under 'datasource'");
        }
    }

    /**
     * Applies JDBC and pool settings for one datasource entry.
     */
    private static void applyDataSource(DataSourceConfig config, Map<?, ?> section) {
        Boolean main = readBoolean(section, KEY_MAIN);
        if (main != null) {
            config.setMain(main);
        }
        config.setDriver(readString(section, "driver"));
        config.setUrl(readString(section, KEY_URL));
        config.setUsername(readString(section, "username"));
        config.setPassword(readString(section, "password"));
        config.setPoolName(readString(section, "pool-name", config.getPoolName()));
        Integer maxPool = readInt(section, "maximum-pool-size");
        if (maxPool != null) {
            config.setMaximumPoolSize(maxPool);
        }
        Integer minIdle = readInt(section, "minimum-idle");
        if (minIdle != null) {
            config.setMinimumIdle(minIdle);
        }
        Long timeout = readLong(section, "connection-timeout");
        if (timeout != null) {
            config.setConnectionTimeout(timeout);
        }
        Long idle = readLong(section, "idle-timeout");
        if (idle != null) {
            config.setIdleTimeout(idle);
        }
        Long lifetime = readLong(section, "max-lifetime");
        if (lifetime != null) {
            config.setMaxLifetime(lifetime);
        }
    }

    /**
     * Applies the MyBatis section nested under one datasource entry.
     */
    private static void applyMyBatis(MyBatisConfig config, Map<?, ?> section) {
        if (section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        Boolean camel = readBoolean(section, "map-underscore-to-camel-case");
        if (camel != null) {
            config.setMapUnderscoreToCamelCase(camel);
        }
        config.getMapperPackages().addAll(readList(section, "mapper-packages"));
        config.getMapperLocations().addAll(readList(section, "mapper-locations"));
        config.getTypeAliasesPackages().addAll(readList(section, "type-aliases-packages"));
        Map<?, ?> settings = sectionOf(section, "settings");
        for (Map.Entry<?, ?> entry : settings.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                config.getSettings().put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
        }
    }

    /**
     * Opens the config resource from the context or system class loader.
     */
    private static InputStream openResource() {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(CONFIG_RESOURCE) : null;
        if (in == null) {
            in = DataConfigLoader.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE);
        }
        return in;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static String readString(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value).trim();
    }

    private static String readString(Map<?, ?> map, String key, String defaultValue) {
        String value = readString(map, key);
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private static Integer readInt(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                LOG.warn("Invalid integer for '" + key + "': " + value);
            }
        }
        return null;
    }

    private static Long readLong(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                LOG.warn("Invalid long for '" + key + "': " + value);
            }
        }
        return null;
    }

    private static Boolean readBoolean(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value != null) {
            String text = String.valueOf(value).trim();
            if (text.endsWith(",")) {
                text = text.substring(0, text.length() - 1).trim();
            }
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
        }
        return null;
    }

    private static List<String> readList(Map<?, ?> map, String key) {
        Object value = map.get(key);
        List<String> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item != null) {
                    String text = String.valueOf(item).trim();
                    if (!text.isEmpty()) {
                        result.add(text);
                    }
                }
            }
        } else if (value != null) {
            String text = String.valueOf(value).trim();
            if (!text.isEmpty()) {
                result.add(text);
            }
        }
        return result;
    }

    /**
     * Applies same-name external overrides and resolves placeholders in the parsed root map.
     * @param root the parsed root map
     * @return a new root map with resolved values
     */
    private static Map<?, ?> resolveRoot(Map<?, ?> root) {
        return PlaceholderResolver.resolveConfig(root);
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> asMap(Object value) {
        return (Map<?, ?>) value;
    }
}
