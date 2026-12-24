package org.tenonframework.web.websocket;

import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.handler.codec.http.HttpHeaders;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PongWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A single established WebSocket connection.
 *
 * <p>Sessions are created after a successful handshake and registered in
 * {@link WebSocketSessionRegistry}. All write operations delegate to the underlying Netty
 * channel and are therefore safe to call from any thread, including the business executor.</p>
 *
 * @author Tang
 */
public final class WebSocketSession {

    /** Embedded channels share a fixed channel id, so a sequence guarantees unique session ids. */
    private static final AtomicLong ID_SEQUENCE = new AtomicLong();

    private final String id;
    private final Channel channel;
    private final String uri;
    private final String path;
    private final String subprotocol;
    private final Map<String, String> headers;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    /**
     * Creates a session from a completed handshake.
     * @param channel the channel
     * @param complete the handshake completion event
     */
    public WebSocketSession(Channel channel, WebSocketServerProtocolHandler.HandshakeComplete complete) {
        this(channel, complete == null ? null : complete.requestUri(),
                complete == null ? null : complete.selectedSubprotocol(),
                complete == null ? null : complete.requestHeaders());
    }

    /**
     * Creates a session with an explicit URI. Useful for tests and programmatic sessions.
     * @param channel the channel
     * @param uri the request URI
     */
    public WebSocketSession(Channel channel, String uri) {
        this(channel, uri, null, null);
    }

    private WebSocketSession(Channel channel, String uri, String subprotocol, HttpHeaders requestHeaders) {
        this.channel = channel;
        this.id = channel.id().asShortText() + "-" + ID_SEQUENCE.incrementAndGet();
        this.uri = uri == null || uri.isEmpty() ? "/" : uri;
        int query = this.uri.indexOf('?');
        this.path = query < 0 ? this.uri : this.uri.substring(0, query);
        this.subprotocol = subprotocol == null || subprotocol.isEmpty() ? null : subprotocol;
        TreeMap<String, String> copy = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (requestHeaders != null) {
            for (Map.Entry<String, String> entry : requestHeaders) {
                copy.put(entry.getKey(), entry.getValue());
            }
        }
        this.headers = Collections.unmodifiableMap(copy);
    }

    /**
     * Returns the stable identifier of this connection.
     * @return the id
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the underlying Netty channel.
     * @return the channel
     */
    public Channel getChannel() {
        return channel;
    }

    /**
     * Returns the handshake URI, including any query string.
     * @return the uri
     */
    public String getUri() {
        return uri;
    }

    /**
     * Returns the handshake path without the query string, used for endpoint path matching.
     * @return the path
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns the negotiated subprotocol, or {@code null} when none was selected.
     * @return the subprotocol
     */
    public String getSubprotocol() {
        return subprotocol;
    }

    /**
     * Returns the handshake headers as a case-insensitive, unmodifiable map.
     * @return the headers
     */
    public Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * Returns a handshake header value.
     * @param name the header name, case insensitive
     * @return the value, or {@code null} when absent
     */
    public String getHeader(String name) {
        return name == null ? null : headers.get(name);
    }

    /**
     * Returns whether the underlying channel is still active.
     * @return the result
     */
    public boolean isOpen() {
        return channel.isActive();
    }

    /**
     * Returns the remote address as text, or {@code null} when unavailable.
     * @return the remote address
     */
    public String getRemoteAddress() {
        return channel.remoteAddress() == null ? null : channel.remoteAddress().toString();
    }

    /**
     * Returns the mutable, thread-safe attribute map of this session.
     * @return the attributes
     */
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    /**
     * Returns a session attribute.
     * @param key the attribute name
     * @param <T> the expected type
     * @return the value, or {@code null} when absent
     */
    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        return key == null ? null : (T) attributes.get(key);
    }

    /**
     * Stores a session attribute.
     * @param key the attribute name
     * @param value the value
     * @return this session
     */
    public WebSocketSession setAttribute(String key, Object value) {
        if (key != null) {
            if (value == null) {
                attributes.remove(key);
            } else {
                attributes.put(key, value);
            }
        }
        return this;
    }

    /**
     * Sends a text frame.
     * @param text the text
     * @return the write future
     */
    public ChannelFuture send(String text) {
        return channel.writeAndFlush(new TextWebSocketFrame(text == null ? "" : text));
    }

    /**
     * Sends a binary frame.
     * @param bytes the payload
     * @return the write future
     */
    public ChannelFuture send(byte[] bytes) {
        return channel.writeAndFlush(new BinaryWebSocketFrame(
                Unpooled.wrappedBuffer(bytes == null ? new byte[0] : bytes)));
    }

    /**
     * Sends a ping frame.
     * @return the write future
     */
    public ChannelFuture ping() {
        return channel.writeAndFlush(new PingWebSocketFrame());
    }

    /**
     * Sends a pong frame.
     * @return the write future
     */
    public ChannelFuture pong() {
        return channel.writeAndFlush(new PongWebSocketFrame());
    }

    /**
     * Closes the connection with the normal closure status.
     * @return the write future of the close frame
     */
    public ChannelFuture close() {
        return close(WebSocketCloseStatus.NORMAL_CLOSURE.code(), "");
    }

    /**
     * Closes the connection with an explicit status and reason.
     * @param statusCode the WebSocket close status code
     * @param reason the reason text
     * @return the write future of the close frame
     */
    public ChannelFuture close(int statusCode, String reason) {
        ChannelFuture future = channel.writeAndFlush(
                new CloseWebSocketFrame(statusCode, reason == null ? "" : reason));
        future.addListener(io.netty.channel.ChannelFutureListener.CLOSE);
        return future;
    }

    /**
     * Returns a readable representation of this session.
     * @return the result
     */
    @Override
    public String toString() {
        return "WebSocketSession{id='" + id + "', path='" + path + "', open=" + isOpen() + "}";
    }
}
