package org.tenonframework.web.websocket;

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
 * Loads WebSocket settings from the {@code web.websocket} section of {@code config.yml}.
 *
 * <p>String values support {@code ${key}} and {@code ${key:defaultValue}} placeholders and all
 * scalar leaves can be overridden by a same-name system property, environment variable, command
 * line argument or test property, using the dotted configuration path. Both kebab-case and
 * camelCase keys are accepted.</p>
 *
 * <pre>
 * web:
 *   websocket:
 *     enabled: true
 *     path: /ws
 *     subprotocols: [chat, json]
 *     max-frame-size: 65536
 *     handshake-timeout-millis: 10000
 *     idle-timeout-seconds: 0
 *     allowed-origins:
 *       - "https://example.com"
 *     check-starts-with: false
 *     drop-pong-frames: true
 *     handle-close-frames: true
 *     dispatch-to-business-pool: true
 * </pre>
 *
 * @author Tang
 */
public final class WebSocketConfigLoader {

    private static final Log LOG = LogFactory.getLog(WebSocketConfigLoader.class);
    private static final String CONFIG_RESOURCE = "config.yml";
    private static final String KEY_WEB = "web";
    private static final String KEY_WEBSOCKET = "websocket";

    private WebSocketConfigLoader() {
    }

    /**
     * Loads WebSocket configuration from the classpath. When the {@code web.websocket} section
     * is absent the returned configuration keeps its conventional defaults, so simply adding
     * this module to the classpath enables a {@code /ws} endpoint.
     * @return the resolved configuration
     */
    public static WebSocketConfiguration load() {
        InputStream in = openResource();
        if (in == null) {
            LOG.warn("config.yml not found; WebSocket will use default settings");
            return new WebSocketConfiguration();
        }
        try (InputStream stream = in) {
            Object loaded = new Yaml(new SafeConstructor()).load(stream);
            if (loaded instanceof Map) {
                Map<?, ?> root = PlaceholderResolver.resolveConfig(asMap(loaded));
                return from(sectionOf(root, KEY_WEB));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse WebSocket settings from config.yml", e);
        }
        return new WebSocketConfiguration();
    }

    /**
     * Applies the {@code web} section (or a {@code web.websocket} section) onto a fresh
     * configuration. Exposed for tests and for callers that already hold a resolved config map.
     * @param webOrWebsocketSection the resolved {@code web} or {@code websocket} map
     * @return the configuration
     */
    public static WebSocketConfiguration from(Map<?, ?> webOrWebsocketSection) {
        WebSocketConfiguration config = new WebSocketConfiguration();
        if (webOrWebsocketSection == null || webOrWebsocketSection.isEmpty()) {
            return config;
        }
        Map<?, ?> section = webOrWebsocketSection.containsKey(KEY_WEBSOCKET)
                ? sectionOf(webOrWebsocketSection, KEY_WEBSOCKET)
                : webOrWebsocketSection;
        apply(config, section);
        return config;
    }

    /**
     * Applies a resolved WebSocket section onto the given configuration.
     * @param config the target configuration
     * @param section the parsed section
     */
    private static void apply(WebSocketConfiguration config, Map<?, ?> section) {
        if (section == null || section.isEmpty()) {
            return;
        }
        Boolean enabled = readBoolean(section, "enabled", "enabled");
        if (enabled != null) {
            config.setEnabled(enabled);
        }
        String path = readString(section, "path", "path");
        if (path != null) {
            config.setPath(path);
        }
        List<String> subprotocols = readList(section, "subprotocols", "subprotocols");
        if (!subprotocols.isEmpty()) {
            config.setSubprotocols(subprotocols);
        }
        Integer maxFrameSize = readInt(section, "max-frame-size", "maxFrameSize");
        if (maxFrameSize != null) {
            config.setMaxFrameSize(maxFrameSize);
        }
        Long handshakeTimeout = readLong(section, "handshake-timeout-millis", "handshakeTimeoutMillis");
        if (handshakeTimeout != null) {
            config.setHandshakeTimeoutMillis(handshakeTimeout);
        }
        Integer idleTimeout = readInt(section, "idle-timeout-seconds", "idleTimeoutSeconds");
        if (idleTimeout != null) {
            config.setIdleTimeoutSeconds(idleTimeout);
        }
        List<String> origins = readList(section, "allowed-origins", "allowedOrigins");
        if (!origins.isEmpty()) {
            config.setAllowedOrigins(origins);
        }
        Boolean checkStartsWith = readBoolean(section, "check-starts-with", "checkStartsWith");
        if (checkStartsWith != null) {
            config.setCheckStartsWith(checkStartsWith);
        }
        Boolean dropPong = readBoolean(section, "drop-pong-frames", "dropPongFrames");
        if (dropPong != null) {
            config.setDropPongFrames(dropPong);
        }
        Boolean handleClose = readBoolean(section, "handle-close-frames", "handleCloseFrames");
        if (handleClose != null) {
            config.setHandleCloseFrames(handleClose);
        }
        Boolean dispatch = readBoolean(section, "dispatch-to-business-pool", "dispatchToBusinessPool");
        if (dispatch != null) {
            config.setDispatchToBusinessPool(dispatch);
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
            in = WebSocketConfigLoader.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE);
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

    private static Integer readInt(Map<?, ?> map, String kebab, String camel) {
        Long value = readLong(map, kebab, camel);
        if (value == null) {
            return null;
        }
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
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
