package org.tenonframework.web.adapt;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import org.tenonframework.web.codec.JacksonObjectMapperFactory;
import org.tenonframework.web.config.SerializationConfig;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

/**
 * Serializes controller results and writes HTTP responses back on the channel event loop.
 *
 * @author Tang
 */
public final class ResponseWriter {

    private static final ObjectMapper DEFAULT_MAPPER =
            JacksonObjectMapperFactory.create(new SerializationConfig());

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
        byte[] bytes;
        try {
            bytes = effective.writeValueAsBytes(body);
        } catch (Exception e) {
            status = HttpResponseStatus.INTERNAL_SERVER_ERROR;
            bytes = "{\"error\":\"serialization failed\"}".getBytes(StandardCharsets.UTF_8);
        }
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(bytes));
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, bytes.length);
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
        byte[] content = bytes == null ? new byte[0] : bytes;
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(content));
        if (headers != null) {
            headers.forEach(response.headers()::set);
        }
        response.headers().set(HttpHeaderNames.CONTENT_TYPE,
                contentType == null || contentType.trim().isEmpty()
                        ? "application/octet-stream" : contentType);
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.length);
        writeAndFlush(ctx, request, response);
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

    /**
     * Serializes and writes a response on the channel event loop.
     * @param ctx the ctx
     * @param request the request
     * @param response the response
     */
    private static void writeAndFlush(ChannelHandlerContext ctx, FullHttpRequest request,
                                      FullHttpResponse response) {
        boolean keepAlive = HttpUtil.isKeepAlive(request);
        if (keepAlive) {
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        }
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }
}
