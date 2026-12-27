package org.tenonframework.server.tomcat;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.tenonframework.server.HttpExchange;
import org.tenonframework.web.adapt.ContentDisposition;
import org.tenonframework.web.adapt.MimeTypes;
import org.tenonframework.web.adapt.StreamBody;
import org.tenonframework.web.multipart.MultipartException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * {@link HttpExchange} backed by a Jakarta Servlet request and response.
 *
 * @author Tang
 */
public final class TomcatExchange implements HttpExchange {

    private static final String JSON_CONTENT_TYPE = "application/json; charset=UTF-8";

    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final int maxRequestSize;
    private byte[] bodyBytes;
    private Map<String, String> headers;

    /**
     * Creates an exchange over a servlet invocation.
     * @param request the servlet request
     * @param response the servlet response
     * @param maxRequestSize the maximum accepted request body size in bytes
     */
    public TomcatExchange(HttpServletRequest request, HttpServletResponse response,
                          int maxRequestSize) {
        this.request = request;
        this.response = response;
        this.maxRequestSize = maxRequestSize;
    }

    @Override
    public String method() {
        return request.getMethod();
    }

    @Override
    public String uri() {
        String path = request.getRequestURI();
        String query = request.getQueryString();
        return query == null || query.isEmpty() ? path : path + "?" + query;
    }

    @Override
    public String protocol() {
        return request.getProtocol();
    }

    @Override
    public String remoteAddress() {
        return request.getRemoteAddr() + ":" + request.getRemotePort();
    }

    @Override
    public String header(String name) {
        return request.getHeader(name);
    }

    @Override
    public Map<String, String> headers() {
        if (headers == null) {
            Map<String, String> map = new HashMap<>();
            Enumeration<String> names = request.getHeaderNames();
            if (names != null) {
                while (names.hasMoreElements()) {
                    String name = names.nextElement();
                    map.put(name, request.getHeader(name));
                }
            }
            headers = map;
        }
        return headers;
    }

    @Override
    public byte[] bodyBytes() {
        if (bodyBytes == null) {
            try (InputStream in = request.getInputStream()) {
                bodyBytes = in.readAllBytes();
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
        String type = request.getContentType();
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
        response.setStatus(status);
        applyHeaders(headers);
        if (response.getContentType() == null) {
            response.setContentType(body.contentType());
        }
        if (body.filename() != null && response.getHeader("Content-Disposition") == null) {
            response.setHeader("Content-Disposition", ContentDisposition.attachment(body.filename()));
        }
        if (body.contentLength() >= 0) {
            response.setContentLengthLong(body.contentLength());
        }
        if ("HEAD".equalsIgnoreCase(method())) {
            if (response.getHeader("Content-Length") == null) {
                response.setContentLength(0);
            }
            return;
        }
        try (InputStream in = body.open(); OutputStream out = response.getOutputStream()) {
            in.transferTo(out);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot stream response body", e);
        }
    }

    @Override
    public void close() {
        // The servlet response is committed when service() returns; nothing to close here.
    }

    private void writeBytes(int status, Map<String, String> headers, String contentType, byte[] bytes) {
        response.setStatus(status);
        applyHeaders(headers);
        if (contentType != null && response.getContentType() == null) {
            response.setContentType(contentType);
        }
        response.setContentLength(bytes.length);
        if ("HEAD".equalsIgnoreCase(method()) || bytes.length == 0) {
            return;
        }
        try (OutputStream out = response.getOutputStream()) {
            out.write(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write HTTP response", e);
        }
    }

    private void applyHeaders(Map<String, String> headers) {
        if (headers != null) {
            headers.forEach(response::setHeader);
        }
    }
}
