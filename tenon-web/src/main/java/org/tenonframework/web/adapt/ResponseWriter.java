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

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

/**
 * Serializes controller results and writes HTTP responses back on the channel event loop.
 *
 * @author Tang
 */
public final class ResponseWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Writes a JSON response to the client.
     * @param ctx the ctx
     * @param request the request
     * @param status the status
     * @param body the body
     */
    public static void writeJson(ChannelHandlerContext ctx, FullHttpRequest request,
                                 HttpResponseStatus status, Object body) {
        writeJson(ctx, request, status, body, Collections.emptyMap());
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
        byte[] bytes;
        try {
            bytes = MAPPER.writeValueAsBytes(body);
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
     * Writes an error response for an unhandled exception.
     * @param ctx the ctx
     * @param request the request
     * @param t the t
     */
    public static void writeError(ChannelHandlerContext ctx, FullHttpRequest request, Throwable t) {
        writeError(ctx, request, t, Collections.emptyMap());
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
        writeError(ctx, request, HttpResponseStatus.INTERNAL_SERVER_ERROR, t, headers);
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
        writeJson(ctx, request, status,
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
