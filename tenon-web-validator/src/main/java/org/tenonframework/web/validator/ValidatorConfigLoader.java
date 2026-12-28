package org.tenonframework.web.validator;

import org.tenonframework.core.config.ConfigResources;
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
 * Loads validator settings from the {@code web.validator} section of {@code config.yml}.
 *
 * <pre>
 * web:
 *   validator:
 *     enabled: true
 *     fail-fast: false
 *     groups:
 *       - com.example.validation.CreateGroup
 * </pre>
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders and
 * same-name overrides, exactly like the main configuration file.</p>
 *
 * @author Tang
 */
public final class ValidatorConfigLoader {

    private static final Log LOG = LogFactory.getLog(ValidatorConfigLoader.class);

    private ValidatorConfigLoader() {
    }

    /**
     * Loads the validator configuration from the classpath.
     * @return the resolved configuration
     */
    public static ValidatorConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds validator configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static ValidatorConfiguration load(Map<String, Object> loaded) {
        ValidatorConfiguration config = new ValidatorConfiguration();
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; validator will use default settings");
            return config;
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            Map<?, ?> web = sectionOf(root, "web");
            Map<?, ?> section = sectionOf(web, "validator");
            applySettings(config, section);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse validator settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies the scalar settings from the {@code web.validator} section.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void applySettings(ValidatorConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        Boolean failFast = readBoolean(section, "fail-fast", "failFast");
        if (failFast != null) {
            config.setFailFast(failFast);
        }
        List<String> groupNames = readList(section, "groups");
        if (!groupNames.isEmpty()) {
            List<Class<?>> groups = new ArrayList<>();
            for (String name : groupNames) {
                Class<?> group = loadGroup(name);
                if (group != null) {
                    groups.add(group);
                }
            }
            config.setGroups(groups);
        }
    }

    private static Class<?> loadGroup(String name) {
        try {
            return Class.forName(name, false, Thread.currentThread().getContextClassLoader());
        } catch (ClassNotFoundException e) {
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException ignored) {
                LOG.warn("Validation group class not found: " + name);
                return null;
            }
        }
    }

    private static InputStream openResource(String path) {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(path) : null;
        if (in == null) {
            in = ValidatorConfigLoader.class.getClassLoader().getResourceAsStream(path);
        }
        return in;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static Boolean readBoolean(Map<?, ?> map, String key) {
        return readBoolean(map, key, key);
    }

    private static Boolean readBoolean(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        LOG.warn("Invalid boolean for '" + kebab + "': " + value);
        return null;
    }

    private static List<String> readList(Map<?, ?> map, String key) {
        Object value = first(map, key, key);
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
            for (String item : String.valueOf(value).split(",")) {
                if (!item.trim().isEmpty()) {
                    result.add(item.trim());
                }
            }
        }
        return result;
    }

    private static Object first(Map<?, ?> map, String kebab, String camel) {
        Object value = map.get(kebab);
        return value != null ? value : map.get(camel);
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> asMap(Object value) {
        return (Map<?, ?>) value;
    }
}
