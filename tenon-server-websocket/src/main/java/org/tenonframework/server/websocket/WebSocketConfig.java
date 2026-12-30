package org.tenonframework.server.websocket;

import jakarta.websocket.server.ServerContainer;
import org.tenonframework.core.config.ConfigResources;
import org.tenonframework.core.tool.PlaceholderResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Configuration for the Jakarta WebSocket (JSR-356) endpoint layer.
 *
 * <p>Values are read from the {@code web.websocket} section of {@code config.yml} using the
 * shared startup configuration root, so placeholders and external overrides behave the same as
 * for the rest of Tenon's configuration:</p>
 * <pre>
 * web:
 *   websocket:
 *     enabled: true
 *     max-text-message-buffer-size: 8192
 *     max-binary-message-buffer-size: 8192
 *     max-session-idle-timeout: 60000
 *     async-send-timeout: 5000
 *     allowed-origins: ["https://app.example.com"]
 * </pre>
 *
 * <p>When {@code allowed-origins} is empty, WebSocket upgrades are restricted to same-origin
 * requests by {@link WebSocketOriginChecker}.</p>
 *
 * @author Tang
 */
public final class WebSocketConfig {

    /** Default maximum text message buffer size in bytes. */
    public static final int DEFAULT_MAX_TEXT_BUFFER_SIZE = 8192;
    /** Default maximum binary message buffer size in bytes. */
    public static final int DEFAULT_MAX_BINARY_BUFFER_SIZE = 8192;

    private static final String KEY_WEB = "web";
    private static final String KEY_WEBSOCKET = "websocket";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_MAX_TEXT = "max-text-message-buffer-size";
    private static final String KEY_MAX_BINARY = "max-binary-message-buffer-size";
    private static final String KEY_IDLE_TIMEOUT = "max-session-idle-timeout";
    private static final String KEY_ASYNC_TIMEOUT = "async-send-timeout";
    private static final String KEY_ALLOWED_ORIGINS = "allowed-origins";
    private static final String KEY_ALLOWED_ORIGINS_ALIAS = "allowedOrigins";

    private boolean enabled = true;
    private int maxTextMessageBufferSize = DEFAULT_MAX_TEXT_BUFFER_SIZE;
    private int maxBinaryMessageBufferSize = DEFAULT_MAX_BINARY_BUFFER_SIZE;
    private long maxSessionIdleTimeout;
    private long asyncSendTimeout;
    private List<String> allowedOrigins = Collections.emptyList();

    /** Creates a configuration with default values. */
    public WebSocketConfig() {
    }

    /**
     * Loads configuration from the active shared configuration root.
     * @return the resolved configuration, never {@code null}
     */
    public static WebSocketConfig load() {
        return load(ConfigResources.activeRoot());
    }

    /**
     * Loads configuration from an already parsed root map.
     * @param root the raw merged configuration sources
     * @return the resolved configuration, never {@code null}
     */
    public static WebSocketConfig load(Map<String, Object> root) {
        WebSocketConfig config = new WebSocketConfig();
        if (root == null || root.isEmpty()) {
            return config;
        }
        Map<String, Object> resolved = PlaceholderResolver.resolveConfig(root);
        Map<?, ?> web = section(resolved, KEY_WEB);
        Map<?, ?> ws = section(web, KEY_WEBSOCKET);
        if (ws.isEmpty()) {
            return config;
        }
        config.enabled = bool(ws.get(KEY_ENABLED), true);
        config.maxTextMessageBufferSize = intValue(ws.get(KEY_MAX_TEXT),
                DEFAULT_MAX_TEXT_BUFFER_SIZE);
        config.maxBinaryMessageBufferSize = intValue(ws.get(KEY_MAX_BINARY),
                DEFAULT_MAX_BINARY_BUFFER_SIZE);
        config.maxSessionIdleTimeout = longValue(ws.get(KEY_IDLE_TIMEOUT), 0L);
        config.asyncSendTimeout = longValue(ws.get(KEY_ASYNC_TIMEOUT), 0L);
        Object origins = ws.get(KEY_ALLOWED_ORIGINS);
        if (origins == null) {
            origins = ws.get(KEY_ALLOWED_ORIGINS_ALIAS);
        }
        config.allowedOrigins = origins == null ? Collections.emptyList() : originsOf(origins);
        return config;
    }

    /** @return whether WebSocket endpoint registration is enabled */
    public boolean isEnabled() {
        return enabled;
    }

    /** @param enabled whether WebSocket endpoint registration is enabled */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** @return the maximum text message buffer size in bytes */
    public int getMaxTextMessageBufferSize() {
        return maxTextMessageBufferSize;
    }

    /** @param bytes the maximum text message buffer size in bytes */
    public void setMaxTextMessageBufferSize(int bytes) {
        this.maxTextMessageBufferSize = bytes;
    }

    /** @return the maximum binary message buffer size in bytes */
    public int getMaxBinaryMessageBufferSize() {
        return maxBinaryMessageBufferSize;
    }

    /** @param bytes the maximum binary message buffer size in bytes */
    public void setMaxBinaryMessageBufferSize(int bytes) {
        this.maxBinaryMessageBufferSize = bytes;
    }

    /** @return the maximum session idle timeout in milliseconds, or {@code 0} for container default */
    public long getMaxSessionIdleTimeout() {
        return maxSessionIdleTimeout;
    }

    /** @param millis the maximum session idle timeout in milliseconds */
    public void setMaxSessionIdleTimeout(long millis) {
        this.maxSessionIdleTimeout = millis;
    }

    /** @return the asynchronous send timeout in milliseconds, or {@code 0} for container default */
    public long getAsyncSendTimeout() {
        return asyncSendTimeout;
    }

    /** @param millis the asynchronous send timeout in milliseconds */
    public void setAsyncSendTimeout(long millis) {
        this.asyncSendTimeout = millis;
    }

    /** @return the configured Origin whitelist, empty for same-origin policy */
    public List<String> getAllowedOrigins() {
        return Collections.unmodifiableList(allowedOrigins);
    }

    /** @param allowedOrigins the Origin whitelist, empty for same-origin policy */
    public void setAllowedOrigins(Iterable<String> allowedOrigins) {
        List<String> values = new ArrayList<>();
        if (allowedOrigins != null) {
            for (String origin : allowedOrigins) {
                if (origin != null && !origin.trim().isEmpty()) {
                    values.add(origin.trim());
                }
            }
        }
        this.allowedOrigins = Collections.unmodifiableList(values);
    }

    /**
     * Applies the configured defaults to a JSR-356 {@link ServerContainer}.
     * @param container the container to configure
     */
    public void apply(ServerContainer container) {
        if (container == null) {
            return;
        }
        if (maxTextMessageBufferSize > 0) {
            container.setDefaultMaxTextMessageBufferSize(maxTextMessageBufferSize);
        }
        if (maxBinaryMessageBufferSize > 0) {
            container.setDefaultMaxBinaryMessageBufferSize(maxBinaryMessageBufferSize);
        }
        if (maxSessionIdleTimeout > 0) {
            container.setDefaultMaxSessionIdleTimeout(maxSessionIdleTimeout);
        }
        if (asyncSendTimeout > 0) {
            container.setAsyncSendTimeout(asyncSendTimeout);
        }
    }

    @Override
    public String toString() {
        return "WebSocketConfig{enabled=" + enabled
                + ", maxTextMessageBufferSize=" + maxTextMessageBufferSize
                + ", maxBinaryMessageBufferSize=" + maxBinaryMessageBufferSize
                + ", maxSessionIdleTimeout=" + maxSessionIdleTimeout
                + ", asyncSendTimeout=" + asyncSendTimeout
                + ", allowedOrigins=" + allowedOrigins + "}";
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> section(Map<?, ?> parent, String key) {
        Object value = parent.get(key);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static boolean bool(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(value).trim());
    }

    private static int intValue(Object value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static List<String> originsOf(Object value) {
        List<String> origins = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).trim().isEmpty()) {
                    origins.add(String.valueOf(item).trim());
                }
            }
        } else if (value != null) {
            for (String item : String.valueOf(value).split(",")) {
                if (!item.trim().isEmpty()) {
                    origins.add(item.trim());
                }
            }
        }
        return Collections.unmodifiableList(origins);
    }

    private static long longValue(Object value, long fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
