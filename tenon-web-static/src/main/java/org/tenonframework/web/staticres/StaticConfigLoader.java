package org.tenonframework.web.staticres;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Loads static resource settings from the {@code web.static} section of {@code config.yml}.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders and all
 * scalar leaves can be overridden by a same-name system property, environment variable, command
 * line argument or test property, using the dotted configuration path. Both kebab-case and
 * camelCase keys are accepted.</p>
 *
 * @author Tang
 */
public final class StaticConfigLoader {

    private static final Log LOG = LogFactory.getLog(StaticConfigLoader.class);
    private static final String KEY_WEB = "web";
    private static final String KEY_STATIC = "static";

    private StaticConfigLoader() {
    }

    /**
     * Loads static resource configuration from the classpath. When the {@code web.static} section
     * is absent the returned configuration keeps its conventional defaults, so simply adding this
     * module to the classpath serves {@code classpath:/static/**}. Set {@code enabled: false} to
     * disable it.
     * @return the resolved configuration
     */
    public static StaticConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds static resource configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static StaticConfiguration load(Map<String, Object> loaded) {
        StaticConfiguration config = new StaticConfiguration();
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; static resource mapping will use default settings");
            return config;
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            Map<?, ?> web = sectionOf(root, KEY_WEB);
            Map<?, ?> section = sectionOf(web, KEY_STATIC);
            apply(config, section);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse static settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies a resolved {@code web.static} section onto the given configuration.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void apply(StaticConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String pathPattern = readString(section, "path-pattern", "pathPattern");
        if (pathPattern != null) {
            config.setPathPattern(pathPattern);
        }
        List<String> locations = readList(section, "locations", "locations");
        if (!locations.isEmpty()) {
            config.setLocations(locations);
        }
        Long cacheSeconds = readLong(section, "cache-seconds", "cacheSeconds");
        if (cacheSeconds != null) {
            config.setCacheSeconds(cacheSeconds);
        }
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static Object first(Map<?, ?> map, String kebab, String camel) {
        Object value = map.get(kebab);
        return value != null ? value : map.get(camel);
    }

    private static String readString(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Boolean readBoolean(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value != null) {
            String text = String.valueOf(value).trim();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
            LOG.warn("Invalid boolean for '" + kebab + "': " + value);
        }
        return null;
    }

    private static Long readLong(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                LOG.warn("Invalid long for '" + kebab + "': " + value);
            }
        }
        return null;
    }

    private static List<String> readList(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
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

}
