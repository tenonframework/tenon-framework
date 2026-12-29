package org.tenonframework.doc.swagger;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads {@code doc.swagger} settings from {@code config.yml}.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders, and scalar
 * leaves can be overridden by same-name system properties, environment variables, command line
 * arguments or {@code @TenonTest(properties = ...)} using the dotted configuration path. Both
 * kebab-case and camelCase keys are accepted.</p>
 *
 * @author Tang
 */
public final class SwaggerConfigLoader {

    private static final Log LOG = LogFactory.getLog(SwaggerConfigLoader.class);
    private static final String KEY_DOC = "doc";
    private static final String KEY_SWAGGER = "swagger";
    private static final String KEY_APP = "app";

    private SwaggerConfigLoader() {
    }

    /**
     * Loads configuration from the active configuration sources.
     * @return the resolved configuration
     */
    public static SwaggerConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static SwaggerConfiguration load(Map<String, Object> loaded) {
        SwaggerConfiguration config = new SwaggerConfiguration();
        if (loaded == null || loaded.isEmpty()) {
            return config;
        }
        Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
        Map<?, ?> app = sectionOf(root, KEY_APP);
        String appName = readString(app, "name");
        if (appName != null && !appName.isEmpty()) {
            config.setDefaultTitle(appName);
        }
        Map<?, ?> section = sectionOf(sectionOf(root, KEY_DOC), KEY_SWAGGER);
        if (section.isEmpty()) {
            return config;
        }
        apply(config, section);
        return config;
    }

    /**
     * Applies a resolved {@code doc.swagger} section onto the given configuration.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void apply(SwaggerConfiguration config, Map<?, ?> section) {
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String path = readString(section, "path");
        if (path != null) {
            config.setPath(normalizePath(path));
        }
        String format = readString(section, "format");
        if (format != null) {
            String lower = format.toLowerCase();
            if ("json".equals(lower) || "yaml".equals(lower) || "yml".equals(lower)) {
                config.setFormat("yaml".equals(lower) ? "yaml" : lower);
            } else {
                LOG.warn("Invalid doc.swagger.format '" + format + "', using json");
            }
        }
        Boolean pretty = readBoolean(section, "pretty");
        if (pretty != null) {
            config.setPretty(pretty);
        }
        setIfPresent(readString(section, "title"), config::setTitle);
        setIfPresent(readString(section, "summary"), config::setSummary);
        setIfPresent(readString(section, "version"), config::setVersion);
        setIfPresent(readString(section, "description"), config::setDescription);
        setIfPresent(readString(section, "terms-of-service", "termsOfService"),
                config::setTermsOfService);

        Map<?, ?> contact = sectionOf(section, "contact");
        setIfPresent(readString(contact, "name"), config::setContactName);
        setIfPresent(readString(contact, "url"), config::setContactUrl);
        setIfPresent(readString(contact, "email"), config::setContactEmail);

        Map<?, ?> license = sectionOf(section, "license");
        setIfPresent(readString(license, "name"), config::setLicenseName);
        setIfPresent(readString(license, "url"), config::setLicenseUrl);
        setIfPresent(readString(license, "identifier"), config::setLicenseIdentifier);

        config.getServers().addAll(readList(section, "servers", "servers"));
        config.getIncludePaths().addAll(readList(section, "include-paths", "includePaths"));
        config.getExcludePaths().addAll(readList(section, "exclude-paths", "excludePaths"));
        config.getSecurity().addAll(readList(section, "security", "security"));
        config.getTags().putAll(readMap(section, "tags"));

        Map<?, ?> schemes = sectionOf(section, "security-schemes", "securitySchemes");
        for (Map.Entry<?, ?> entry : schemes.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String name = String.valueOf(entry.getKey()).trim();
            if (name.isEmpty()) {
                continue;
            }
            Map<?, ?> values = entry.getValue() instanceof Map
                    ? (Map<?, ?>) entry.getValue() : Collections.emptyMap();
            SwaggerConfiguration.SecuritySchemeConfig scheme =
                    new SwaggerConfiguration.SecuritySchemeConfig();
            setIfPresent(readString(values, "type"), scheme::setType);
            setIfPresent(readString(values, "description"), scheme::setDescription);
            setIfPresent(readString(values, "name"), scheme::setName);
            setIfPresent(readString(values, "in"), scheme::setIn);
            setIfPresent(readString(values, "scheme"), scheme::setScheme);
            setIfPresent(readString(values, "bearer-format", "bearerFormat"),
                    scheme::setBearerFormat);
            setIfPresent(readString(values, "openid-connect-url", "openIdConnectUrl"),
                    scheme::setOpenIdConnectUrl);
            config.getSecuritySchemes().put(name, scheme);
        }
    }

    private static String normalizePath(String path) {
        String trimmed = path.trim();
        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }
        while (trimmed.length() > 1 && trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static void setIfPresent(String value, java.util.function.Consumer<String> setter) {
        if (value != null && !value.isEmpty()) {
            setter.accept(value);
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

    private static Object first(Map<?, ?> map, String kebab, String camel) {
        Object value = map.get(kebab);
        return value != null ? value : map.get(camel);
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
                LOG.warn("Invalid boolean for 'doc.swagger." + key + "': " + value);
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

    private static Map<String, String> readMap(Map<?, ?> map, String key) {
        Object value = map.get(key);
        Map<String, String> result = new LinkedHashMap<>();
        if (value instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    String name = String.valueOf(entry.getKey()).trim();
                    String description = String.valueOf(entry.getValue()).trim();
                    if (!name.isEmpty()) {
                        result.put(name, description);
                    }
                }
            }
        }
        return result;
    }
}
