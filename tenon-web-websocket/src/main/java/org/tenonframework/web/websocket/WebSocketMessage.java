package org.tenonframework.web.websocket;

import io.netty.buffer.ByteBufUtil;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PongWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;

/**
 * Immutable snapshot of an inbound WebSocket frame.
 *
 * <p>Netty releases frames after the inbound handler returns, so payloads are copied into this
 * value object before endpoint callbacks are dispatched. Text frames expose their content as a
 * string, binary frames as a defensive copy of the bytes.</p>
 *
 * @author Tang
 */
public final class WebSocketMessage {

    /** Frame categories delivered to endpoints. */
    public enum Type {
        /** A UTF-8 text frame. */
        TEXT,
        /** A binary frame. */
        BINARY,
        /** A ping frame. */
        PING,
        /** A pong frame, only delivered when {@code drop-pong-frames} is false. */
        PONG,
        /** A close frame; {@link #getStatusCode()} and {@link #getReason()} carry the details. */
        CLOSE
    }

    private final Type type;
    private final String text;
    private final byte[] bytes;
    private final int statusCode;
    private final String reason;

    private WebSocketMessage(Type type, String text, byte[] bytes, int statusCode, String reason) {
        this.type = type;
        this.text = text;
        this.bytes = bytes;
        this.statusCode = statusCode;
        this.reason = reason;
    }

    /**
     * Copies the content of an inbound frame into a message snapshot.
     * @param frame the inbound frame
     * @return the message
     */
    public static WebSocketMessage of(WebSocketFrame frame) {
        if (frame instanceof TextWebSocketFrame) {
            return new WebSocketMessage(Type.TEXT, ((TextWebSocketFrame) frame).text(), null, -1, null);
        }
        if (frame instanceof BinaryWebSocketFrame) {
            return new WebSocketMessage(Type.BINARY, null, ByteBufUtil.getBytes(frame.content()), -1, null);
        }
        if (frame instanceof CloseWebSocketFrame) {
            CloseWebSocketFrame close = (CloseWebSocketFrame) frame;
            return new WebSocketMessage(Type.CLOSE, null, null,
                    close.statusCode(), close.reasonText() == null ? "" : close.reasonText());
        }
        if (frame instanceof PingWebSocketFrame) {
            return new WebSocketMessage(Type.PING, null, ByteBufUtil.getBytes(frame.content()), -1, null);
        }
        if (frame instanceof PongWebSocketFrame) {
            return new WebSocketMessage(Type.PONG, null, ByteBufUtil.getBytes(frame.content()), -1, null);
        }
        return new WebSocketMessage(Type.BINARY, null, ByteBufUtil.getBytes(frame.content()), -1, null);
    }

    /**
     * Returns the frame type.
     * @return the type
     */
    public Type getType() {
        return type;
    }

    /**
     * Returns the text payload, or {@code null} for non-text frames.
     * @return the text
     */
    public String getText() {
        return text;
    }

    /**
     * Returns a copy of the binary payload, or {@code null} for text and close frames.
     * @return the bytes
     */
    public byte[] getBytes() {
        return bytes == null ? null : bytes.clone();
    }

    /**
     * Returns the close status code, or {@code -1} for non-close frames.
     * @return the status code
     */
    public int getStatusCode() {
        return statusCode;
    }

    /**
     * Returns the close reason, or {@code null} for non-close frames.
     * @return the reason
     */
    public String getReason() {
        return reason;
    }

    /**
     * Returns whether this is a text frame.
     * @return the result
     */
    public boolean isText() {
        return type == Type.TEXT;
    }

    /**
     * Returns whether this is a binary frame.
     * @return the result
     */
    public boolean isBinary() {
        return type == Type.BINARY;
    }

    /**
     * Returns whether this is a close frame.
     * @return the result
     */
    public boolean isClose() {
        return type == Type.CLOSE;
    }

    /**
     * Returns a readable representation of this message.
     * @return the result
     */
    @Override
    public String toString() {
        return "WebSocketMessage{type=" + type + ", text=" + text
                + ", bytes=" + (bytes == null ? "null" : bytes.length)
                + ", statusCode=" + statusCode + ", reason='" + reason + "'}";
    }
}
