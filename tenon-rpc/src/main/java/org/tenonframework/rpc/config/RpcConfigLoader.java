package org.tenonframework.rpc.config;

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
 * Loads transport-neutral RPC settings from the {@code rpc} section of {@code config.yml}.
 *
 * <pre>
 * rpc:
 *   enabled: true
 *   timeout-millis: 3000
 *   retries: 2
 *   retry-delay-millis: 100
 *   retry-on: [timeout, connect, unavailable]
 *   propagation:
 *     enabled: true
 *     prefix: x-tenon-
 * </pre>
 *
 * <p>All scalar leaves support {@code ${key}} / {@code ${key:default}} placeholders and external
 * overrides using the dotted configuration path.</p>
 *
 * @author Tang
 */
public final class RpcConfigLoader {

    private static final Log LOG = LogFactory.getLog(RpcConfigLoader.class);
    private static final String KEY_RPC = "rpc";

    private RpcConfigLoader() {
    }

    /**
     * Loads RPC configuration from the merged application configuration.
     * @return the resolved configuration
     */
    public static RpcConfiguration load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Builds RPC configuration from an already loaded raw configuration map.
     * @param loaded the raw merged root map
     * @return the resolved configuration
     */
    public static RpcConfiguration load(Map<String, Object> loaded) {
        if (loaded.isEmpty()) {
            LOG.warn("config.yml not found; RPC will use default settings");
            return new RpcConfiguration();
        }
        try {
            Map<?, ?> root = PlaceholderResolver.resolveConfig(loaded);
            return from(sectionOf(root, KEY_RPC));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse RPC settings from config.yml", e);
        }
    }

    /**
     * Applies a resolved {@code rpc} section onto a fresh configuration. Exposed for tests and
     * callers that already hold a resolved configuration map.
     * @param rpcSection the {@code rpc} map
     * @return the configuration
     */
    public static RpcConfiguration from(Map<?, ?> rpcSection) {
        RpcConfiguration config = new RpcConfiguration();
        if (rpcSection == null || rpcSection.isEmpty()) {
            return config;
        }
        Boolean enabled = readBoolean(rpcSection, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        Long timeout = readLong(rpcSection, "timeout-millis", "timeoutMillis");
        if (timeout != null) {
            config.setTimeoutMillis(timeout);
        }
        Long retries = readLong(rpcSection, "retries", "retries");
        if (retries != null) {
            config.setRetries((int) Math.max(0, Math.min(Integer.MAX_VALUE, retries)));
        }
        Long delay = readLong(rpcSection, "retry-delay-millis", "retryDelayMillis");
        if (delay != null) {
            config.setRetryDelayMillis(delay);
        }
        List<String> retryOn = readList(rpcSection, "retry-on", "retryOn");
        if (!retryOn.isEmpty()) {
            Set<String> categories = new LinkedHashSet<>();
            for (String item : retryOn) {
                categories.add(item.toLowerCase(java.util.Locale.ROOT));
            }
            config.setRetryOn(categories);
        }
        Map<?, ?> propagation = sectionOf(rpcSection, "propagation");
        Boolean propagationEnabled = readBoolean(propagation, "enabled", "enabled");
        if (propagationEnabled != null) {
            config.setPropagationEnabled(propagationEnabled);
        }
        String prefix = readString(propagation, "prefix", "prefix");
        if (prefix != null) {
            config.setPropagationPrefix(prefix);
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
                result.add(text);
            }
        }
        return result;
    }
}
