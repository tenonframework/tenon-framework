package org.tenonframework.web.cors;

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
 * Loads CORS settings from the {@code web.cors} section of {@code config.yml}.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders and all
 * scalar leaves can be overridden by a same-name system property, environment variable, command
 * line argument or test property, using the dotted configuration path. Both kebab-case and
 * camelCase keys are accepted.</p>
 *
 * <pre>
 * web:
 *   cors:
 *     enabled: true
 *     allowed-origins:
 *       - "https://example.com"
 *     allowed-methods: [GET, POST, PUT, DELETE, OPTIONS]
 *     allowed-headers: [Content-Type, Authorization]
 *     exposed-headers: [X-Request-Id]
 *     allow-credentials: true
 *     max-age: 3600
 *     path-patterns:
 *       - /api/**
 * </pre>
 *
 * @author Tang
 */
public final class CorsConfigLoader {

    private static final Log LOG = LogFactory.getLog(CorsConfigLoader.class);
    private static final String CONFIG_RESOURCE = "config.yml";
    private static final String KEY_WEB = "web";
    private static final String KEY_CORS = "cors";

    private CorsConfigLoader() {
    }

    /**
     * Loads CORS configuration from the classpath. When the {@code web.cors} section is absent
     * the returned configuration keeps its conventional defaults, so simply adding this module
     * to the classpath enables a permissive CORS policy. Set {@code enabled: false} to disable.
     * @return the resolved configuration
     */
    public static CorsConfiguration load() {
        CorsConfiguration config = new CorsConfiguration();
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found; CORS will use default settings");
            return config;
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            if (loaded instanceof Map) {
                Map<?, ?> root = PlaceholderResolver.resolveConfig(asMap(loaded));
                Map<?, ?> web = sectionOf(root, KEY_WEB);
                Map<?, ?> cors = sectionOf(web, KEY_CORS);
                apply(config, cors);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse CORS settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies a resolved CORS section onto the given configuration.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void apply(CorsConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        List<String> origins = readList(section, "allowed-origins", "allowedOrigins");
        if (!origins.isEmpty()) {
            config.setAllowedOrigins(origins);
        }
        List<String> methods = readList(section, "allowed-methods", "allowedMethods");
        if (!methods.isEmpty()) {
            config.setAllowedMethods(methods);
        }
        List<String> headers = readList(section, "allowed-headers", "allowedHeaders");
        if (!headers.isEmpty()) {
            config.setAllowedHeaders(headers);
        }
        List<String> exposed = readList(section, "exposed-headers", "exposedHeaders");
        if (!exposed.isEmpty()) {
            config.setExposedHeaders(exposed);
        }
        Boolean credentials = readBoolean(section, "allow-credentials", "allowCredentials");
        if (credentials != null) {
            config.setAllowCredentials(credentials);
        }
        Long maxAge = readLong(section, "max-age", "maxAge");
        if (maxAge != null) {
            config.setMaxAge(maxAge);
        }
        List<String> patterns = readList(section, "path-patterns", "pathPatterns");
        if (!patterns.isEmpty()) {
            config.setPathPatterns(patterns);
        }
    }

    /**
     * Opens the config resource from the context or system class loader.
     * @return the stream, or {@code null} when absent
     */
    private static InputStream openResource() {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        InputStream in = context != null ? context.getResourceAsStream(CONFIG_RESOURCE) : null;
        if (in == null) {
            in = CorsConfigLoader.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE);
        }
        return in;
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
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
                for (String item : text.split(",")) {
                    if (!item.trim().isEmpty()) {
                        result.add(item.trim());
                    }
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
