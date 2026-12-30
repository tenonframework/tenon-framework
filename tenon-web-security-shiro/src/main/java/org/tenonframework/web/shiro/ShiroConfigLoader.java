package org.tenonframework.web.shiro;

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
 * Loads Apache Shiro settings from {@code config.yml}.
 *
 * <p>The preferred section is {@code web.security.shiro}; {@code web.shiro} is accepted as a
 * shorter alias. String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders
 * and every scalar leaf can be overridden by a same-name system property, environment variable,
 * command line argument or test property using its dotted configuration path. Both kebab-case and
 * camelCase keys are accepted.</p>
 *
 * <pre>
 * web:
 *   security:
 *     shiro:
 *       enabled: true
 *       login-url: /login
 *       unauthorized-url: /403
 *       session-cookie-name: TENONSESSIONID
 *       session-cookie-secure: true
 *       session-timeout: 1800000
 *       credential-hash-algorithm: SHA-256
 *       credential-hash-iterations: 10000
 *       users:
 *         - username: admin
 *           # Pre-hash production passwords with YamlRealm.encodePassword(...)
 *           password: admin123
 *           roles: [admin]
 *       roles:
 *         admin: [user:*, system:*]
 *         user: [user:read]
 *       filter-chains:
 *         /login: anon
 *         /public/**: anon
 *         /admin/**: authc, roles[admin]
 *         /api/**: authc, perms[user:read]
 *         /**: authc
 * </pre>
 *
 * @author Tang
 */
public final class ShiroConfigLoader {

    private static final Log LOG = LogFactory.getLog(ShiroConfigLoader.class);

    private ShiroConfigLoader() {
    }

    /**
     * Loads the Shiro configuration from the classpath. When the section is absent the returned
     * configuration keeps its defaults, which means no filter chain is registered and the
     * integration remains a no-op. Set {@code enabled: false} to disable it explicitly.
     * @return the resolved configuration
     */
    public static ShiroConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds Shiro configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static ShiroConfiguration load(Map<String, Object> loaded) {
        ShiroConfiguration config = new ShiroConfiguration();
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; Shiro will use default settings");
            return config;
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            Map<?, ?> web = sectionOf(root, "web");
            Map<?, ?> security = sectionOf(web, "security");
            Map<?, ?> shiro = sectionOf(security, "shiro");
            if (shiro.isEmpty()) {
                shiro = sectionOf(web, "shiro");
            }
            apply(config, shiro);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse Shiro settings from config.yml", e);
        }
        return config;
    }

    /**
     * Applies a resolved Shiro section onto the given configuration.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void apply(ShiroConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String loginUrl = readString(section, "login-url", "loginUrl");
        if (loginUrl != null) {
            config.setLoginUrl(loginUrl);
        }
        String unauthorizedUrl = readString(section, "unauthorized-url", "unauthorizedUrl");
        if (unauthorizedUrl != null) {
            config.setUnauthorizedUrl(unauthorizedUrl);
        }
        String cookie = readString(section, "session-cookie-name", "sessionCookieName");
        if (cookie != null) {
            config.setSessionCookieName(cookie);
        }
        Boolean cookieSecure = readBoolean(section, "session-cookie-secure");
        if (cookieSecure != null) {
            config.setSessionCookieSecure(cookieSecure);
        }
        Long timeout = readLong(section, "session-timeout", "sessionTimeout");
        if (timeout != null) {
            config.setSessionTimeout(timeout);
        }
        String algorithm = readString(section,
                "credential-hash-algorithm", "credentialHashAlgorithm");
        if (algorithm != null) {
            config.setCredentialHashAlgorithm(algorithm);
        }
        Long iterations = readLong(section, "credential-hash-iterations", "credentialHashIterations");
        if (iterations != null) {
            if (iterations < 1 || iterations > 1_000_000) {
                throw new IllegalArgumentException("Invalid credential-hash-iterations: " + iterations);
            }
            config.setCredentialHashIterations(iterations.intValue());
        }
        applyUsers(config, first(section, "users", "users"));
        applyRoles(config, first(section, "roles", "roles"));
        applyChains(config, first(section, "filter-chains", "filterChains"));
    }

    private static void applyUsers(ShiroConfiguration config, Object value) {
        if (!(value instanceof List)) {
            return;
        }
        for (Object item : (List<?>) value) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<?, ?> userMap = (Map<?, ?>) item;
            String username = readString(userMap, "username", "username");
            if (username == null) {
                username = readString(userMap, "name", "name");
            }
            if (username == null) {
                LOG.warn("Ignoring a Shiro user without a username");
                continue;
            }
            ShiroConfiguration.UserDefinition user = new ShiroConfiguration.UserDefinition();
            user.setUsername(username);
            user.setPassword(readString(userMap, "password", "password"));
            user.setRoles(readList(userMap, "roles", "roles"));
            user.setPermissions(readList(userMap, "permissions", "permissions"));
            config.addUser(user);
        }
    }

    private static void applyRoles(ShiroConfiguration config, Object value) {
        if (!(value instanceof Map)) {
            return;
        }
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            config.addRole(String.valueOf(entry.getKey()), valuesOf(entry.getValue()));
        }
    }

    private static void applyChains(ShiroConfiguration config, Object value) {
        if (!(value instanceof Map)) {
            return;
        }
        Map<String, String> chains = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            // A scalar definition is kept verbatim: comma-splitting it would break
            // bracketed arguments such as roles[admin,ops].
            Object raw = entry.getValue();
            String definition;
            if (raw instanceof List) {
                List<String> definitions = new ArrayList<>();
                for (Object item : (List<?>) raw) {
                    if (item != null && !String.valueOf(item).trim().isEmpty()) {
                        definitions.add(String.valueOf(item).trim());
                    }
                }
                definition = String.join(", ", definitions);
            } else {
                definition = raw == null ? "" : String.valueOf(raw).trim();
            }
            chains.put(String.valueOf(entry.getKey()), definition);
        }
        config.setFilterChains(chains);
    }

    private static Map<?, ?> sectionOf(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static String readString(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Boolean readBoolean(Map<?, ?> map, String kebab) {
        Object value = first(map, kebab, kebab);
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
        return valuesOf(first(map, kebab, camel));
    }

    /**
     * Normalizes a scalar, list or comma-separated scalar into a list of trimmed strings.
     * @param value the raw value
     * @return the values
     */
    private static List<String> valuesOf(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item != null && !String.valueOf(item).trim().isEmpty()) {
                    result.add(String.valueOf(item).trim());
                }
            }
        } else if (value != null) {
            for (String item : String.valueOf(value).trim().split(",")) {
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

}
