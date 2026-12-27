package org.tenonframework.server.undertow;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.undertow.server.HttpServerExchange;
import io.undertow.util.HeaderMap;
import io.undertow.util.HeaderValues;
import io.undertow.util.Headers;
import org.tenonframework.server.HttpExchange;
import org.tenonframework.web.adapt.ContentDisposition;
import org.tenonframework.web.adapt.MimeTypes;
import org.tenonframework.web.adapt.StreamBody;
import org.tenonframework.web.multipart.MultipartException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link HttpExchange} backed by an Undertow {@link HttpServerExchange} in blocking mode.
 *
 * @author Tang
 */
public final class UndertowExchange implements HttpExchange {

    private static final String JSON_CONTENT_TYPE = "application/json; charset=UTF-8";

    private final HttpServerExchange exchange;
    private final int maxRequestSize;
    private final AtomicBoolean closed = new AtomicBoolean();
    private byte[] bodyBytes;
    private Map<String, String> headers;

    /**
     * Creates an exchange over an Undertow request.
     * @param exchange the native exchange, already in blocking mode
     * @param maxRequestSize the maximum accepted request body size in bytes
     */
    public UndertowExchange(HttpServerExchange exchange, int maxRequestSize) {
        this.exchange = exchange;
        this.maxRequestSize = maxRequestSize;
    }

    @Override
    public String method() {
        return exchange.getRequestMethod().toString();
    }

    @Override
    public String uri() {
        String path = exchange.getRequestURI();
        String query = exchange.getQueryString();
        return query == null || query.isEmpty() ? path : path + "?" + query;
    }

    @Override
    public String protocol() {
        return exchange.getProtocol().toString();
    }

    @Override
    public String remoteAddress() {
        return exchange.getConnection().getPeerAddress() == null
                ? null : exchange.getConnection().getPeerAddress().toString();
    }

    @Override
    public String header(String name) {
        return exchange.getRequestHeaders().getFirst(name);
    }

    @Override
    public Map<String, String> headers() {
        if (headers == null) {
            Map<String, String> map = new HashMap<>();
            HeaderMap source = exchange.getRequestHeaders();
            for (HeaderValues values : source) {
                if (!values.isEmpty()) {
                    map.put(values.getHeaderName().toString(), values.getFirst());
                }
            }
            headers = map;
        }
        return headers;
    }

    @Override
    public byte[] bodyBytes() {
        if (bodyBytes == null) {
            // Do not close Undertow's blocking input stream here: shutdownReads() can terminate
            // the fixed-length response sink before the response is written. endExchange()
            // closes the blocking exchange (including its input stream).
            try {
                bodyBytes = exchange.getInputStream().readAllBytes();
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read request body", e);
            }
            if (maxRequestSize > 0 && bodyBytes.length > maxRequestSize) {
                throw new MultipartException(413, "Request body exceeds max-request-size " + maxRequestSize);
            }
        }
        return bodyBytes;
    }

    @Override
    public boolean isMultipart() {
        String type = header("Content-Type");
        return type != null && type.toLowerCase().startsWith("multipart/form-data");
    }

    @Override
    public void writeJson(ObjectMapper mapper, int status, Object body, Map<String, String> headers) {
        byte[] bytes;
        try {
            bytes = mapper.writeValueAsBytes(body);
        } catch (Exception e) {
            status = 500;
            bytes = "{\"error\":\"serialization failed\"}".getBytes(StandardCharsets.UTF_8);
        }
        writeBytes(status, headers, JSON_CONTENT_TYPE, bytes);
    }

    @Override
    public void writeRaw(int status, Map<String, String> headers, String contentType,
                         byte[] bytes, String filename) {
        byte[] content = bytes == null ? new byte[0] : bytes;
        Map<String, String> responseHeaders = new HashMap<>(headers == null ? Map.of() : headers);
        String type = contentType == null || contentType.trim().isEmpty()
                ? MimeTypes.OCTET_STREAM : contentType;
        if (!responseHeaders.containsKey("Content-Type")) {
            responseHeaders.put("Content-Type", type);
        }
        if (filename != null && !responseHeaders.containsKey("Content-Disposition")) {
            responseHeaders.put("Content-Disposition", ContentDisposition.attachment(filename));
        }
        writeBytes(status, responseHeaders, type, content);
    }

    @Override
    public void writeEmpty(int status, Map<String, String> headers) {
        writeBytes(status, headers, null, new byte[0]);
    }

    @Override
    public void writeStream(int status, Map<String, String> headers, StreamBody body) {
        exchange.setStatusCode(status);
        applyHeaders(headers);
        if (!exchange.getResponseHeaders().contains(Headers.CONTENT_TYPE)) {
            exchange.getResponseHeaders().put(Headers.CONTENT_TYPE, body.contentType());
        }
        if (body.filename() != null && !exchange.getResponseHeaders().contains(Headers.CONTENT_DISPOSITION)) {
            exchange.getResponseHeaders().put(Headers.CONTENT_DISPOSITION,
                    ContentDisposition.attachment(body.filename()));
        }
        if (body.contentLength() >= 0) {
            exchange.getResponseHeaders().put(Headers.CONTENT_LENGTH, String.valueOf(body.contentLength()));
        }
        if (isHead()) {
            if (!exchange.getResponseHeaders().contains(Headers.CONTENT_LENGTH)) {
                exchange.getResponseHeaders().put(Headers.CONTENT_LENGTH, "0");
            }
            return;
        }
        try (InputStream in = body.open(); OutputStream out = exchange.getOutputStream()) {
            in.transferTo(out);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot stream response body", e);
        }
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try {
                if (exchange.isBlocking()) {
                    exchange.getOutputStream().flush();
                }
            } catch (IOException ignored) {
                // The client may already have disconnected.
            }
            try {
                exchange.endExchange();
            } catch (Exception ignored) {
                // The exchange may already be complete.
            }
        }
    }

    private boolean isHead() {
        return "HEAD".equalsIgnoreCase(method());
    }

    private void writeBytes(int status, Map<String, String> headers, String contentType, byte[] bytes) {
        exchange.setStatusCode(status);
        applyHeaders(headers);
        if (contentType != null && !exchange.getResponseHeaders().contains(Headers.CONTENT_TYPE)) {
            exchange.getResponseHeaders().put(Headers.CONTENT_TYPE, contentType);
        }
        exchange.getResponseHeaders().put(Headers.CONTENT_LENGTH, String.valueOf(bytes.length));
        if (isHead() || bytes.length == 0) {
            return;
        }
        try (OutputStream out = exchange.getOutputStream()) {
            out.write(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write HTTP response", e);
        }
    }

    private void applyHeaders(Map<String, String> headers) {
        if (headers != null) {
            headers.forEach((key, value) -> exchange.getResponseHeaders().put(
                    io.undertow.util.HttpString.tryFromString(key), value));
        }
    }
}
