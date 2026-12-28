package org.tenonframework.rpc.registry.etcd.config;

import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads etcd registry settings from the {@code rpc.etcd} section of {@code config.yml}.
 *
 * <pre>
 * rpc:
 *   etcd:
 *     enabled: true
 *     endpoints: [http://127.0.0.1:2379]
 *     prefix: /tenon/rpc
 *     ttl-seconds: 15
 *     connect-timeout-millis: 3000
 *     refresh-interval-seconds: 5
 *     user: ""
 *     password: ""
 * </pre>
 *
 * @author Tang
 */
public final class EtcdConfigLoader {

    private static final Log LOG = LogFactory.getLog(EtcdConfigLoader.class);
    private static final String KEY_RPC = "rpc";
    private static final String KEY_ETCD = "etcd";

    private EtcdConfigLoader() {
    }

    /**
     * Loads etcd registry configuration from the merged application configuration.
     * @return the resolved configuration
     */
    public static EtcdConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds etcd registry configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static EtcdConfiguration load(Map<String, Object> loaded) {
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; etcd registry will use default settings");
            return new EtcdConfiguration();
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            return from(sectionOf(root, KEY_RPC));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse etcd registry settings from config.yml", e);
        }
    }

    /**
     * Applies a resolved {@code rpc} section (or a direct {@code rpc.etcd} section) onto a fresh
     * configuration. Exposed for tests and callers already holding a resolved configuration map.
     * @param rpcOrEtcdSection the resolved map
     * @return the configuration
     */
    public static EtcdConfiguration from(Map<?, ?> rpcOrEtcdSection) {
        EtcdConfiguration config = new EtcdConfiguration();
        if (rpcOrEtcdSection == null || rpcOrEtcdSection.isEmpty()) {
            return config;
        }
        Map<?, ?> section = rpcOrEtcdSection.containsKey(KEY_ETCD)
                ? sectionOf(rpcOrEtcdSection, KEY_ETCD) : rpcOrEtcdSection;
        Boolean enabled = readBoolean(section, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        List<String> endpoints = readList(section, "endpoints", "endpoints");
        if (!endpoints.isEmpty()) {
            config.setEndpoints(new LinkedHashSet<>(endpoints));
        }
        String prefix = readString(section, "prefix", "prefix");
        if (prefix != null) {
            config.setPrefix(prefix);
        }
        Long ttl = readLong(section, "ttl-seconds", "ttlSeconds");
        if (ttl != null) {
            config.setTtlSeconds(ttl);
        }
        Long timeout = readLong(section, "connect-timeout-millis", "connectTimeoutMillis");
        if (timeout != null) {
            config.setConnectTimeoutMillis(timeout);
        }
        Long refresh = readLong(section, "refresh-interval-seconds", "refreshIntervalSeconds");
        if (refresh != null) {
            config.setRefreshIntervalSeconds(refresh);
        }
        String user = readString(section, "user", "user");
        if (user != null) {
            config.setUser(user);
        }
        String password = readString(section, "password", "password");
        if (password != null) {
            config.setPassword(password);
        }
        return config;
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
        return value == null ? null : String.valueOf(value).trim();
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
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            LOG.warn("Invalid number for '" + kebab + "': " + value);
            return null;
        }
    }

    private static List<String> readList(Map<?, ?> map, String kebab, String camel) {
        Object value = first(map, kebab, camel);
        List<String> result = new ArrayList<>();
        if (value instanceof List<?>) {
            for (Object item : (List<?>) value) {
                if (item != null) {
                    result.add(String.valueOf(item).trim());
                }
            }
        } else if (value != null) {
            String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"[]".equals(text)) {
                for (String item : text.split(",")) {
                    result.add(item.trim());
                }
            }
        }
        return result;
    }
}
