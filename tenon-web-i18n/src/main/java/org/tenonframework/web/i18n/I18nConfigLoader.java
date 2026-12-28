package org.tenonframework.web.i18n;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads internationalization settings from the {@code web.i18n} section of {@code config.yml}
 * and from the YAML message resources listed there.
 *
 * <pre>
 * web:
 *   i18n:
 *     enabled: true
 *     default-locale: zh-CN
 *     supported-locales: [zh-CN, en-US]
 *     locale-param: lang
 *     locale-header: Accept-Language
 *     write-content-language: true
 *     fallback-to-default: true
 *     resources:
 *       - classpath:i18n/messages.yml
 *     messages:
 *       zh_CN:
 *         greeting: "你好，{0}"
 *       en_US:
 *         greeting: "Hello, {0}"
 * </pre>
 *
 * <p>A message resource uses the same locale-keyed structure. String values support
 * {@code ${key}} and {@code ${key:defaultValue}} placeholders and same-name overrides, exactly
 * like the main configuration file.</p>
 *
 * @author Tang
 */
public final class I18nConfigLoader {

    private static final Log LOG = LogFactory.getLog(I18nConfigLoader.class);
    private static final String CLASSPATH_PREFIX = "classpath:";

    private I18nConfigLoader() {
    }

    /**
     * Loads the i18n configuration and all declared message resources from the classpath.
     * @return the resolved configuration
     */
    public static I18nConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds i18n configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static I18nConfiguration load(Map<String, Object> loaded) {
        I18nConfiguration config = new I18nConfiguration();
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; i18n will use default settings");
            return config;
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            Map<?, ?> web = sectionOf(root, "web");
            Map<?, ?> i18n = sectionOf(web, "i18n");
            applySettings(config, i18n);

            // Resource files are applied first; inline messages in config.yml take precedence.
            for (String resource : config.getResources()) {
                loadResource(config, resource);
            }
            applyMessages(config, sectionOf(i18n, "messages"));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse i18n settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies the scalar settings from the {@code web.i18n} section.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void applySettings(I18nConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String defaultLocale = readString(section, "default-locale", "defaultLocale");
        if (defaultLocale != null) {
            config.setDefaultLocale(defaultLocale);
        }
        List<String> supported = readList(section, "supported-locales", "supportedLocales");
        if (!supported.isEmpty()) {
            config.setSupportedLocales(supported.toArray(new String[0]));
        }
        String parameter = readString(section, "locale-param", "localeParam");
        if (parameter != null) {
            config.setLocaleParameter(parameter);
        }
        String header = readString(section, "locale-header", "localeHeader");
        if (header != null) {
            config.setLocaleHeader(header);
        }
        Boolean contentLanguage = readBoolean(section, "write-content-language", "writeContentLanguage");
        if (contentLanguage != null) {
            config.setWriteContentLanguage(contentLanguage);
        }
        Boolean fallback = readBoolean(section, "fallback-to-default", "fallbackToDefault");
        if (fallback != null) {
            config.setFallbackToDefault(fallback);
        }
        List<String> resources = readList(section, "resources");
        if (!resources.isEmpty()) {
            config.setResources(resources);
        }
    }

    /**
     * Loads a message resource from the classpath.
     * @param config the target configuration
     * @param location the configured location, optionally prefixed with {@code classpath:}
     */
    private static void loadResource(I18nConfiguration config, String location) {
        String path = location.startsWith(CLASSPATH_PREFIX)
                ? location.substring(CLASSPATH_PREFIX.length()) : location;
        InputStream in = openResource(path);
        if (in == null) {
            LOG.warn("Message resource not found: " + location);
            return;
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(stream);
            if (loaded instanceof Map) {
                applyMessages(config, PlaceholderResolver.resolveConfig(asMap(loaded)));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse message resource: " + location, e);
        }
    }

    /**
     * Applies a locale-keyed message map. A {@code messages} wrapper is accepted, and plain
     * scalar keys are treated as messages in the default locale.
     * @param config the target configuration
     * @param section the parsed messages
     */
    private static void applyMessages(I18nConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        for (Map.Entry<?, ?> entry : section.entrySet()) {
            Object key = entry.getKey();
            Object value = entry.getValue();
            if (key == null) {
                continue;
            }
            String name = String.valueOf(key);
            if ("messages".equals(name) && value instanceof Map) {
                applyMessages(config, (Map<?, ?>) value);
                continue;
            }
            if (value instanceof Map) {
                Locale locale = "default".equalsIgnoreCase(name)
                        ? config.getDefaultLocale() : I18nConfiguration.parseLocale(name);
                if (locale == null) {
                    LOG.warn("Ignoring message section with invalid locale: " + name);
                    continue;
                }
                Map<String, String> flat = new LinkedHashMap<>();
                flattenMessages((Map<?, ?>) value, "", flat);
                flat.forEach((messageKey, message) -> config.addMessage(locale, messageKey, message));
            } else if (value != null) {
                config.addMessage(config.getDefaultLocale(), name, String.valueOf(value));
            }
        }
    }

    /**
     * Flattens nested message maps into dotted keys.
     * @param source the source map
     * @param prefix the current key prefix
     * @param target the flattened messages
     */
    private static void flattenMessages(Map<?, ?> source, String prefix, Map<String, String> target) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (entry.getValue() instanceof Map) {
                flattenMessages((Map<?, ?>) entry.getValue(), path, target);
            } else {
                target.put(path, String.valueOf(entry.getValue()));
            }
        }
    }

    /**
     * Opens a classpath resource using the context class loader first.
     * @param path the resource path
     * @return the stream, or {@code null} when absent
     */
    private static InputStream openResource(String path) {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(path) : null;
        if (in == null) {
            in = I18nConfigLoader.class.getClassLoader().getResourceAsStream(path);
        }
        return in;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static String readString(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        return value == null ? null : String.valueOf(value).trim();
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
        return readList(map, key, key);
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
