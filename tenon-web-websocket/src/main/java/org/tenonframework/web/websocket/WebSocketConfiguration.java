package org.tenonframework.web.websocket;

import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Settings for the WebSocket endpoint layer.
 *
 * <p>An instance can be declared as a {@code @Bean} for programmatic configuration, or created
 * by {@link WebSocketConfigLoader} from the {@code web.websocket} section of {@code config.yml}.
 * Adding this module to the classpath is enough to enable a {@code /ws} endpoint; set
 * {@code enabled: false} to turn it off.</p>
 *
 * @author Tang
 */
public final class WebSocketConfiguration {

    /** Default handshake path. */
    public static final String DEFAULT_PATH = "/ws";
    /** Default maximum payload length of a single frame, in bytes. */
    public static final int DEFAULT_MAX_FRAME_SIZE = 65536;
    /** Default handshake timeout in milliseconds. */
    public static final long DEFAULT_HANDSHAKE_TIMEOUT_MILLIS = 10000L;

    private boolean enabled = true;
    private String path = DEFAULT_PATH;
    private final List<String> subprotocols = new ArrayList<>();
    private int maxFrameSize = DEFAULT_MAX_FRAME_SIZE;
    private long handshakeTimeoutMillis = DEFAULT_HANDSHAKE_TIMEOUT_MILLIS;
    private int idleTimeoutSeconds;
    private final List<String> allowedOrigins = new ArrayList<>();
    private boolean checkStartsWith;
    private boolean dropPongFrames = true;
    private boolean handleCloseFrames;
    private boolean dispatchToBusinessPool = true;

    /**
     * Creates a configuration with conventional defaults.
     */
    public WebSocketConfiguration() {
    }

    /**
     * Returns whether WebSocket handling is enabled.
     * @return the result
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables WebSocket handling. When disabled no handler is added to the pipeline.
     * @param enabled the enabled flag
     * @return this configuration
     */
    public WebSocketConfiguration setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * Returns the handshake path.
     * @return the path, always starting with {@code /}
     */
    public String getPath() {
        return path;
    }

    /**
     * Sets the handshake path. Empty or relative values fall back to {@value #DEFAULT_PATH}.
     * @param path the path
     * @return this configuration
     */
    public WebSocketConfiguration setPath(String path) {
        if (path == null || path.trim().isEmpty()) {
            this.path = DEFAULT_PATH;
        } else {
            String trimmed = path.trim();
            this.path = trimmed.startsWith("/") ? trimmed : "/" + trimmed;
        }
        return this;
    }

    /**
     * Returns the advertised subprotocols.
     * @return an unmodifiable view of the subprotocols
     */
    public List<String> getSubprotocols() {
        return Collections.unmodifiableList(subprotocols);
    }

    /**
     * Replaces the advertised subprotocols.
     * @param subprotocols the subprotocol names
     * @return this configuration
     */
    public WebSocketConfiguration setSubprotocols(String... subprotocols) {
        return setSubprotocols(subprotocols == null ? null : java.util.Arrays.asList(subprotocols));
    }

    /**
     * Replaces the advertised subprotocols.
     * @param subprotocols the subprotocol names
     * @return this configuration
     */
    public WebSocketConfiguration setSubprotocols(Iterable<String> subprotocols) {
        this.subprotocols.clear();
        if (subprotocols != null) {
            for (String value : subprotocols) {
                if (value != null && !value.trim().isEmpty()) {
                    this.subprotocols.add(value.trim());
                }
            }
        }
        return this;
    }

    /**
     * Returns the maximum payload length of a single frame, in bytes.
     * @return the maximum frame size
     */
    public int getMaxFrameSize() {
        return maxFrameSize;
    }

    /**
     * Sets the maximum payload length of a single frame. Values below one are clamped to one.
     * @param maxFrameSize the maximum frame size in bytes
     * @return this configuration
     */
    public WebSocketConfiguration setMaxFrameSize(int maxFrameSize) {
        this.maxFrameSize = Math.max(1, maxFrameSize);
        return this;
    }

    /**
     * Returns the handshake timeout in milliseconds.
     * @return the handshake timeout
     */
    public long getHandshakeTimeoutMillis() {
        return handshakeTimeoutMillis;
    }

    /**
     * Sets the handshake timeout in milliseconds. Negative values are clamped to zero.
     * @param handshakeTimeoutMillis the handshake timeout
     * @return this configuration
     */
    public WebSocketConfiguration setHandshakeTimeoutMillis(long handshakeTimeoutMillis) {
        this.handshakeTimeoutMillis = Math.max(0L, handshakeTimeoutMillis);
        return this;
    }

    /**
     * Returns the idle timeout in seconds, or zero when idle detection is disabled.
     * @return the idle timeout
     */
    public int getIdleTimeoutSeconds() {
        return idleTimeoutSeconds;
    }

    /**
     * Sets the idle timeout in seconds. A positive value adds an {@code IdleStateHandler} that
     * closes inactive connections; zero disables idle detection.
     * @param idleTimeoutSeconds the idle timeout
     * @return this configuration
     */
    public WebSocketConfiguration setIdleTimeoutSeconds(int idleTimeoutSeconds) {
        this.idleTimeoutSeconds = Math.max(0, idleTimeoutSeconds);
        return this;
    }

    /**
     * Returns the permitted handshake origins. An empty list accepts any origin.
     * @return an unmodifiable view of the origins
     */
    public List<String> getAllowedOrigins() {
        return Collections.unmodifiableList(allowedOrigins);
    }

    /**
     * Replaces the permitted handshake origins.
     * @param origins the origins
     * @return this configuration
     */
    public WebSocketConfiguration setAllowedOrigins(String... origins) {
        return setAllowedOrigins(origins == null ? null : java.util.Arrays.asList(origins));
    }

    /**
     * Replaces the permitted handshake origins.
     * @param origins the origins
     * @return this configuration
     */
    public WebSocketConfiguration setAllowedOrigins(Iterable<String> origins) {
        this.allowedOrigins.clear();
        if (origins != null) {
            for (String value : origins) {
                if (value != null && !value.trim().isEmpty()) {
                    this.allowedOrigins.add(value.trim());
                }
            }
        }
        return this;
    }

    /**
     * Returns whether the handshake path is matched by prefix, allowing endpoints such as
     * {@code /ws/chat} under a configured {@code /ws} path.
     * @return the result
     */
    public boolean isCheckStartsWith() {
        return checkStartsWith;
    }

    /**
     * Enables or disables prefix matching of the handshake path.
     * @param checkStartsWith the flag
     * @return this configuration
     */
    public WebSocketConfiguration setCheckStartsWith(boolean checkStartsWith) {
        this.checkStartsWith = checkStartsWith;
        return this;
    }

    /**
     * Returns whether inbound pong frames are dropped by Netty.
     * @return the result
     */
    public boolean isDropPongFrames() {
        return dropPongFrames;
    }

    /**
     * Sets whether inbound pong frames are dropped by Netty.
     * @param dropPongFrames the flag
     * @return this configuration
     */
    public WebSocketConfiguration setDropPongFrames(boolean dropPongFrames) {
        this.dropPongFrames = dropPongFrames;
        return this;
    }

    /**
     * Returns whether Netty consumes inbound close frames instead of delivering them to
     * endpoints. Disabled by default so that {@code WebSocketHandler.onClose} receives the
     * actual status code and reason, and the framework answers the close frame itself.
     * @return the result
     */
    public boolean isHandleCloseFrames() {
        return handleCloseFrames;
    }

    /**
     * Sets whether Netty answers inbound close frames automatically.
     * @param handleCloseFrames the flag
     * @return this configuration
     */
    public WebSocketConfiguration setHandleCloseFrames(boolean handleCloseFrames) {
        this.handleCloseFrames = handleCloseFrames;
        return this;
    }

    /**
     * Returns whether endpoint callbacks are dispatched to the business executor instead of
     * running on the Netty event loop.
     * @return the result
     */
    public boolean isDispatchToBusinessPool() {
        return dispatchToBusinessPool;
    }

    /**
     * Sets where endpoint callbacks run. Disabling dispatch keeps callbacks on the event loop,
     * which is convenient for embedded-channel tests but unsafe for blocking work.
     * @param dispatchToBusinessPool the flag
     * @return this configuration
     */
    public WebSocketConfiguration setDispatchToBusinessPool(boolean dispatchToBusinessPool) {
        this.dispatchToBusinessPool = dispatchToBusinessPool;
        return this;
    }

    /**
     * Builds the Netty protocol configuration matching these settings.
     * @return the protocol configuration
     */
    public WebSocketServerProtocolConfig toProtocolConfig() {
        WebSocketServerProtocolConfig.Builder builder = WebSocketServerProtocolConfig.newBuilder()
                .websocketPath(path)
                .subprotocols(String.join(",", subprotocols))
                .checkStartsWith(checkStartsWith)
                .handshakeTimeoutMillis(handshakeTimeoutMillis)
                .maxFramePayloadLength(maxFrameSize)
                .dropPongFrames(dropPongFrames)
                .handleCloseFrames(handleCloseFrames)
                // The frame handler answers close frames, so suppress Netty's automatic one.
                .sendCloseFrame(null);
        if (!allowedOrigins.isEmpty()) {
            builder.allowedOrigins(allowedOrigins);
        }
        return builder.build();
    }

    /**
     * Returns a readable representation of this configuration.
     * @return the result
     */
    @Override
    public String toString() {
        return "WebSocketConfiguration{enabled=" + enabled + ", path='" + path + "'"
                + ", subprotocols=" + subprotocols + ", maxFrameSize=" + maxFrameSize
                + ", handshakeTimeoutMillis=" + handshakeTimeoutMillis
                + ", idleTimeoutSeconds=" + idleTimeoutSeconds
                + ", allowedOrigins=" + allowedOrigins + ", checkStartsWith=" + checkStartsWith
                + ", dropPongFrames=" + dropPongFrames + ", handleCloseFrames=" + handleCloseFrames
                + ", dispatchToBusinessPool=" + dispatchToBusinessPool + "}";
    }
}
