package org.tenonframework.web.adapt;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.DefaultHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpChunkedInput;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpResponse;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.stream.ChunkedStream;
import io.netty.util.AsciiString;
import org.tenonframework.web.codec.JacksonObjectMapperFactory;
import org.tenonframework.web.config.SerializationConfig;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;

/**
 * Writes controller results and raw or streamed bodies back on the channel event loop.
 *
 * @author Tang
 */
public final class ResponseWriter {

    private static final ObjectMapper DEFAULT_MAPPER =
            JacksonObjectMapperFactory.create(new SerializationConfig());
    private static final AsciiString JSON_CONTENT_TYPE =
            AsciiString.cached("application/json; charset=UTF-8");

    /**
     * Writes the response body according to its type: {@link RawBody} as raw bytes,
     * {@link StreamBody} as a chunked stream, anything else as JSON.
     * @param mapper the configured object mapper
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the body
     * @param headers the headers
     */
    public static void writeBody(ObjectMapper mapper, ChannelHandlerContext ctx, FullHttpRequest request,
                                 HttpResponseStatus status, Object body, Map<String, String> headers) {
        if (body instanceof RawBody) {
            RawBody raw = (RawBody) body;
            writeBytes(ctx, request, status, raw.contentType(), raw.content(), raw.filename(), headers);
        } else if (body instanceof StreamBody) {
            writeStream(ctx, request, status, (StreamBody) body, headers);
        } else {
            writeJson(mapper, ctx, request, status, body, headers);
        }
    }

    /**
     * Writes a JSON response to the client.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the body
     */
    public static void writeJson(ChannelHandlerContext ctx, FullHttpRequest request,
                                 HttpResponseStatus status, Object body) {
        writeJson(DEFAULT_MAPPER, ctx, request, status, body, Collections.emptyMap());
    }

    /**
     * Writes a JSON response with additional response headers.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the body
     * @param headers the headers
     */
    public static void writeJson(ChannelHandlerContext ctx, FullHttpRequest request,
                                 HttpResponseStatus status, Object body, Map<String, String> headers) {
        writeJson(DEFAULT_MAPPER, ctx, request, status, body, headers);
    }

    /**
     * Writes a JSON response with a caller-supplied object mapper.
     * @param mapper the configured object mapper
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the body
     * @param headers the headers
     */
    public static void writeJson(ObjectMapper mapper, ChannelHandlerContext ctx,
                                 FullHttpRequest request, HttpResponseStatus status, Object body,
                                 Map<String, String> headers) {
        ObjectMapper effective = mapper == null ? DEFAULT_MAPPER : mapper;
        // Prefetch a pooled buffer sized to the payload shape so large JSON responses
        // avoid repeated ByteBuf growth/copy cycles while small responses stay cheap.
        int initialCapacity = body instanceof Collection<?> list
                ? Math.min(65536, Math.max(4096, list.size() * 512))
                : 4096;
        ByteBuf buffer = PooledByteBufAllocator.DEFAULT.buffer(initialCapacity);
        int length;
        try {
            try (ByteBufOutputStream out = new ByteBufOutputStream(buffer)) {
                effective.writeValue((OutputStream) out, body);
            }
            length = buffer.readableBytes();
        } catch (Exception e) {
            buffer.release();
            byte[] fallback = "{\"error\":\"serialization failed\"}".getBytes(StandardCharsets.UTF_8);
            buffer = Unpooled.wrappedBuffer(fallback);
            length = fallback.length;
            status = HttpResponseStatus.INTERNAL_SERVER_ERROR;
        }
        boolean head = isHead(request);
        if (head) {
            buffer.release();
        }
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status,
                head ? Unpooled.EMPTY_BUFFER : buffer);
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        if (!response.headers().contains(HttpHeaderNames.CONTENT_TYPE)) {
            response.headers().set(HttpHeaderNames.CONTENT_TYPE, JSON_CONTENT_TYPE);
        }
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, length);
        writeAndFlush(ctx, request, response);
    }

    /**
     * Writes a response with no body, carrying only status and headers. Intended for
     * filter short-circuits such as CORS preflight, which must not have a JSON payload.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param headers the headers
     */
    public static void writeEmpty(ChannelHandlerContext ctx, FullHttpRequest request,
                                  HttpResponseStatus status, Map<String, String> headers) {
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.EMPTY_BUFFER);
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, 0);
        writeAndFlush(ctx, request, response);
    }

    /**
     * Writes a response with raw bytes and an explicit content type. Used for static files and
     * other preformatted payloads that must not be serialized as JSON.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param contentType the content type
     * @param bytes the response bytes
     * @param headers the response headers
     */
    public static void writeBytes(ChannelHandlerContext ctx, FullHttpRequest request,
                                  HttpResponseStatus status, String contentType, byte[] bytes,
                                  Map<String, String> headers) {
        writeBytes(ctx, request, status, contentType, bytes, null, headers);
    }

    /**
     * Writes raw bytes, optionally as a download. A user-supplied {@code Content-Type} or
     * {@code Content-Disposition} header takes precedence over the generated values.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param contentType the content type
     * @param bytes the response bytes
     * @param filename the download file name, or {@code null} to serve inline
     * @param headers the response headers
     */
    public static void writeBytes(ChannelHandlerContext ctx, FullHttpRequest request,
                                  HttpResponseStatus status, String contentType, byte[] bytes,
                                  String filename, Map<String, String> headers) {
        byte[] content = bytes == null ? new byte[0] : bytes;
        boolean head = isHead(request);
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status,
                head ? Unpooled.EMPTY_BUFFER : Unpooled.wrappedBuffer(content));
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        if (!response.headers().contains(HttpHeaderNames.CONTENT_TYPE)) {
            response.headers().set(HttpHeaderNames.CONTENT_TYPE,
                    contentType == null || contentType.trim().isEmpty()
                            ? MimeTypes.OCTET_STREAM : contentType);
        }
        if (filename != null
                && !response.headers().contains(HttpHeaderNames.CONTENT_DISPOSITION)) {
            response.headers().set(HttpHeaderNames.CONTENT_DISPOSITION,
                    ContentDisposition.attachment(filename));
        }
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.length);
        writeAndFlush(ctx, request, response);
    }

    /**
     * Writes a streamed body through Netty's {@code ChunkedWriteHandler}, without buffering the
     * payload. {@code HEAD} requests receive headers only.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the stream body
     * @param headers the response headers
     */
    public static void writeStream(ChannelHandlerContext ctx, FullHttpRequest request,
                                   HttpResponseStatus status, StreamBody body,
                                   Map<String, String> headers) {
        boolean head = isHead(request);
        InputStream in = null;
        if (!head) {
            try {
                in = body.open();
            } catch (Exception e) {
                writeError(ctx, request, HttpResponseStatus.INTERNAL_SERVER_ERROR, e, headers);
                return;
            }
        }
        DefaultHttpResponse response = new DefaultHttpResponse(HttpVersion.HTTP_1_1, status);
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        if (!response.headers().contains(HttpHeaderNames.CONTENT_TYPE)) {
            response.headers().set(HttpHeaderNames.CONTENT_TYPE, body.contentType());
        }
        if (body.filename() != null
                && !response.headers().contains(HttpHeaderNames.CONTENT_DISPOSITION)) {
            response.headers().set(HttpHeaderNames.CONTENT_DISPOSITION,
                    ContentDisposition.attachment(body.filename()));
        }
        if (body.contentLength() >= 0) {
            HttpUtil.setContentLength(response, body.contentLength());
        } else if (!head) {
            HttpUtil.setTransferEncodingChunked(response, true);
        }
        boolean keepAlive = applyConnection(response, request);
        if (head) {
            // A full response terminates the message explicitly; writing a plain HttpResponse
            // with a Content-Length here would leave clients waiting for bytes that never arrive.
            FullHttpResponse headResponse = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1, status, Unpooled.EMPTY_BUFFER);
            headResponse.headers().set(response.headers());
            headResponse.headers().set(HttpHeaderNames.CONTENT_LENGTH,
                    body.contentLength() >= 0 ? body.contentLength() : 0);
            writeAndFlush(ctx, request, headResponse);
            return;
        }
        ctx.write(response);
        ChannelFuture future = ctx.writeAndFlush(new HttpChunkedInput(new ChunkedStream(in)));
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    /**
     * Writes an error response for an unhandled exception.
     * @param ctx the ctx
     * @param request the request
     * @param t the t
     */
    public static void writeError(ChannelHandlerContext ctx, FullHttpRequest request, Throwable t) {
        writeError(DEFAULT_MAPPER, ctx, request, HttpResponseStatus.INTERNAL_SERVER_ERROR, t,
                Collections.emptyMap());
    }

    /**
     * Writes an error response with additional response headers.
     * @param ctx the ctx
     * @param request the request
     * @param t the t
     * @param headers the headers collected during request processing
     */
    public static void writeError(ChannelHandlerContext ctx, FullHttpRequest request,
                                  Throwable t, Map<String, String> headers) {
        writeError(DEFAULT_MAPPER, ctx, request, HttpResponseStatus.INTERNAL_SERVER_ERROR, t, headers);
    }

    /**
     * Writes an error response with an explicit status and additional response headers.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param t the t
     * @param headers the headers collected during request processing
     */
    public static void writeError(ChannelHandlerContext ctx, FullHttpRequest request,
                                  HttpResponseStatus status, Throwable t, Map<String, String> headers) {
        writeError(DEFAULT_MAPPER, ctx, request, status, t, headers);
    }

    /**
     * Writes an error response with a caller-supplied object mapper.
     * @param mapper the configured object mapper
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param t the t
     * @param headers the headers collected during request processing
     */
    public static void writeError(ObjectMapper mapper, ChannelHandlerContext ctx,
                                  FullHttpRequest request, HttpResponseStatus status, Throwable t,
                                  Map<String, String> headers) {
        writeJson(mapper, ctx, request, status,
                Collections.singletonMap("error", String.valueOf(t.getMessage())), headers);
    }

    private static boolean isHead(FullHttpRequest request) {
        return request != null && request.method() != null
                && "HEAD".equalsIgnoreCase(request.method().name());
    }

    /**
     * Applies connection handling and returns whether the connection should be kept alive.
     */
    private static boolean applyConnection(HttpResponse response, FullHttpRequest request) {
        boolean keepAlive = HttpUtil.isKeepAlive(request);
        if (!keepAlive) {
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);
        } else if (request != null && !request.protocolVersion().isKeepAliveDefault()) {
            // HTTP/1.1 is persistent by default, so no Connection header is needed. Only
            // HTTP/1.0 clients require an explicit keep-alive acknowledgement.
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        }
        return keepAlive;
    }

    /**
     * Writes a complete response on the channel event loop.
     * @param ctx the ctx
     * @param request the request
     * @param response the response
     */
    private static void writeAndFlush(ChannelHandlerContext ctx, FullHttpRequest request,
                                      HttpResponse response) {
        boolean keepAlive = applyConnection(response, request);
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }
}
