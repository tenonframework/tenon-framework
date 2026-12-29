package org.tenonframework.doc.swagger.ui;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.Collections;
import java.util.Map;

/**
 * Loads {@code doc.swagger-ui} settings from {@code config.yml} and defaults the document URL to
 * {@code doc.swagger.path}. String values support {@code ${key}} and {@code ${key:defaultValue}}
 * placeholders, and scalar leaves can be overridden by system properties, environment variables,
 * command line arguments or test properties using the dotted configuration path. Both kebab-case
 * and camelCase keys are accepted.
 *
 * @author Tang
 */
public final class SwaggerUiConfigLoader {

    private static final Log LOG = LogFactory.getLog(SwaggerUiConfigLoader.class);
    private static final String KEY_DOC = "doc";
    private static final String KEY_SWAGGER = "swagger";
    private static final String KEY_SWAGGER_UI = "swagger-ui";

    private SwaggerUiConfigLoader() {
    }

    /**
     * Loads configuration from the active configuration sources.
     * @return the resolved configuration
     */
    public static SwaggerUiConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static SwaggerUiConfiguration load(Map<String, Object> loaded) {
        SwaggerUiConfiguration config = new SwaggerUiConfiguration();
        if (loaded == null || loaded.isEmpty()) {
            return config;
        }
        Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
        Map<?, ?> swagger = sectionOf(sectionOf(root, KEY_DOC), KEY_SWAGGER);
        String docPath = readString(swagger, "path");
        if (docPath != null) {
            config.setDefaultDocPath(docPath);
        }
        Map<?, ?> section = sectionOf(sectionOf(root, KEY_DOC), KEY_SWAGGER_UI, "swaggerUi");
        if (section.isEmpty()) {
            return config;
        }
        apply(config, section);
        return config;
    }

    private static void apply(SwaggerUiConfiguration config, Map<?, ?> section) {
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String path = readString(section, "path");
        if (path != null) {
            config.setPath(path);
        }
        String docPath = readString(section, "doc-path", "docPath");
        if (docPath != null) {
            config.setDocPath(docPath);
        }
        String title = readString(section, "title");
        if (title != null) {
            config.setTitle(title);
        }
        Long cacheSeconds = readLong(section, "cache-seconds", "cacheSeconds");
        if (cacheSeconds != null) {
            config.setCacheSeconds(cacheSeconds);
        }
        Boolean deepLinking = readBoolean(section, "deep-linking", "deepLinking");
        if (deepLinking != null) {
            config.setDeepLinking(deepLinking);
        }
        Boolean tryItOut = readBoolean(section, "try-it-out-enabled", "tryItOutEnabled");
        if (tryItOut != null) {
            config.setTryItOutEnabled(tryItOut);
        }
        Boolean persist = readBoolean(section, "persist-authorization", "persistAuthorization");
        if (persist != null) {
            config.setPersistAuthorization(persist);
        }
        String expansion = readString(section, "doc-expansion", "docExpansion");
        if (expansion != null) {
            config.setDocExpansion(expansion);
        }
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String... keys) {
        for (String key : keys) {
            Object value = parent.get(key);
            if (value instanceof Map) {
                return (Map<?, ?>) value;
            }
        }
        return Collections.emptyMap();
    }

    private static String readString(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                String text = String.valueOf(value).trim();
                return text.isEmpty() ? null : text;
            }
        }
        return null;
    }

    private static Boolean readBoolean(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value instanceof Boolean) {
                return (Boolean) value;
            }
            if (value != null) {
                String text = String.valueOf(value).trim();
                if ("true".equalsIgnoreCase(text)) {
                    return Boolean.TRUE;
                }
                if ("false".equalsIgnoreCase(text)) {
                    return Boolean.FALSE;
                }
                LOG.warn("Invalid boolean for 'doc.swagger-ui." + key + "': " + value);
            }
        }
        return null;
    }

    private static Long readLong(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            if (value != null) {
                try {
                    return Long.parseLong(String.valueOf(value).trim());
                } catch (NumberFormatException ignored) {
                    LOG.warn("Invalid long for 'doc.swagger-ui." + key + "': " + value);
                }
            }
        }
        return null;
    }
}
