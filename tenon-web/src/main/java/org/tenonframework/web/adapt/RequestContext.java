package org.tenonframework.web.adapt;

import io.netty.buffer.ByteBufUtil;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.QueryStringDecoder;
import io.netty.handler.codec.http.cookie.Cookie;
import io.netty.handler.codec.http.cookie.ServerCookieDecoder;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import org.tenonframework.web.config.MultipartConfig;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable snapshot of a Netty HTTP request used by the web layer.
 *
 * <p>Multipart parsing is deferred until a form field or file accessor is called, so requests
 * that do not use uploads never create temporary files. The body is decoded to a string only
 * for non-multipart requests.</p>
 *
 * @author Tang
 */
public final class RequestContext {

    /** Headers inspected, in order, to resolve the client's real IP address. */
    private static final String[] IP_HEADERS = {
            "X-Forwarded-For", "X-Real-IP", "X-Client-IP",
            "Proxy-Client-IP", "WL-Proxy-Client-IP", "HTTP_CLIENT_IP", "HTTP_X_FORWARDED_FOR"
    };

    private final String method;
    private final String path;
    private final String uri;
    private final String protocol;
    private final String contentType;
    private final String remoteAddress;
    private final String realIp;
    private final Map<String, List<String>> queryParams;
    private final Map<String, String> headers = new HashMap<>();
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private final Map<String, Object> attributes = new HashMap<>();
    private final byte[] bodyBytes;
    private final String body;
    private final boolean multipart;
    private final MultipartConfig multipartConfig;
    private final FullHttpRequest multipartRequest;

    private MultipartData multipartData;

    /**
     * Creates a new RequestContext with default multipart settings.
     * @param request the request
     */
    public RequestContext(FullHttpRequest request) {
        this(request, null, new MultipartConfig());
    }

    /**
     * Creates a new RequestContext with default multipart settings.
     * @param request the request
     * @param remoteAddress the client remote address, or {@code null} when unavailable
     */
    public RequestContext(FullHttpRequest request, String remoteAddress) {
        this(request, remoteAddress, new MultipartConfig());
    }

    /**
     * Creates a new RequestContext.
     * @param request the request
     * @param remoteAddress the client remote address, or {@code null} when unavailable
     * @param multipartConfig the multipart upload configuration
     */
    public RequestContext(FullHttpRequest request, String remoteAddress,
                          MultipartConfig multipartConfig) {
        this.method = request.method().name();
        this.uri = request.uri();
        QueryStringDecoder decoder = new QueryStringDecoder(request.uri(), StandardCharsets.UTF_8);
        this.path = decoder.path();
        this.queryParams = decoder.parameters();
        this.bodyBytes = ByteBufUtil.getBytes(request.content());
        this.multipart = HttpPostRequestDecoder.isMultipart(request);
        this.body = multipart ? "" : new String(bodyBytes, StandardCharsets.UTF_8);
        this.protocol = request.protocolVersion().text();
        this.remoteAddress = remoteAddress;
        request.headers().forEach(entry -> headers.put(entry.getKey(), entry.getValue()));
        this.contentType = request.headers().get(HttpHeaderNames.CONTENT_TYPE);
        String cookieHeader = request.headers().get(HttpHeaderNames.COOKIE);
        if (cookieHeader != null && !cookieHeader.isEmpty()) {
            for (Cookie cookie : ServerCookieDecoder.STRICT.decode(cookieHeader)) {
                cookies.put(cookie.name(), cookie.value());
            }
        }
        this.realIp = resolveRealIp();
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
        this.multipartRequest = request;
    }

    /**
     * Returns the parsed multipart snapshot, parsing it on first access.
     * @return the multipart data, never {@code null}
     */
    private MultipartData data() {
        if (multipartData == null) {
            multipartData = MultipartParser.parse(multipartRequest, multipartConfig);
        }
        return multipartData;
    }

    /**
     * Resolves the client's real IP from proxy headers, falling back to the socket address.
     * @return the real IP, or {@code null} when it cannot be determined
     */
    private String resolveRealIp() {
        for (String name : IP_HEADERS) {
            String value = headerIgnoreCase(name);
            if (value == null || value.isEmpty()) {
                continue;
            }
            int comma = value.indexOf(',');
            String candidate = (comma >= 0 ? value.substring(0, comma) : value).trim();
            if (!candidate.isEmpty() && !"unknown".equalsIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return stripPort(remoteAddress);
    }

    /**
     * Returns a header value using a case-insensitive name lookup.
     * @param name the header name
     * @return the header value, or {@code null} when absent
     */
    private String headerIgnoreCase(String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /**
     * Removes the port and any leading slash from a socket address string.
     * @param address the address, for example {@code /127.0.0.1:8080}
     * @return the host part, or {@code null} when the input is absent
     */
    private static String stripPort(String address) {
        if (address == null || address.isEmpty()) {
            return null;
        }
        String value = address.startsWith("/") ? address.substring(1) : address;
        int port = value.lastIndexOf(':');
        return port > 0 ? value.substring(0, port) : value;
    }

    /**
     * Returns the HTTP method of the request.
     * @return the method
     */
    public String getMethod() {
        return method;
    }

    /**
     * Returns the request path.
     * @return the path
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns the full request URI including the query string.
     * @return the URI
     */
    public String getUri() {
        return uri;
    }

    /**
     * Returns the HTTP protocol version text.
     * @return the protocol
     */
    public String getProtocol() {
        return protocol;
    }

    /**
     * Returns the Content-Type header value.
     * @return the content type
     */
    public String getContentType() {
        return contentType;
    }

    /**
     * Returns the client remote address.
     * @return the remote address
     */
    public String getRemoteAddress() {
        return remoteAddress;
    }

    /**
     * Returns the client's real IP address, resolved from proxy headers or the socket address.
     * @return the real IP, or {@code null} when it cannot be determined
     */
    public String getRealIp() {
        return realIp;
    }

    /**
     * Returns all cookies sent with the request.
     * @return the cookies
     */
    public Map<String, String> getCookies() {
        return Collections.unmodifiableMap(cookies);
    }

    /**
     * Returns all query parameters.
     * @return the query parameters
     */
    public Map<String, List<String>> getQueryParams() {
        return queryParams;
    }

    /**
     * Returns all request headers.
     * @return the headers
     */
    public Map<String, String> getHeaders() {
        return Collections.unmodifiableMap(headers);
    }

    /**
     * Returns the first value of a query parameter.
     * @param name the name
     * @return the value, or {@code null} when absent
     */
    public String query(String name) {
        List<String> values = queryParams.get(name);
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    /**
     * Returns the request body as a string. Multipart requests return an empty string because
     * their content is exposed through {@link #files()} and {@link #formFields()}.
     * @return the body text
     */
    public String getBody() {
        return body;
    }

    /**
     * Returns a fresh input stream over the raw request body bytes.
     * Each call returns an independent stream, so the body can be read more than once.
     * @return the body stream, never {@code null}
     */
    public InputStream getBodyStream() {
        return new ByteArrayInputStream(bodyBytes);
    }

    /**
     * Returns the value of a request header.
     * @param name the name
     * @return the value, or {@code null} when absent
     */
    public String header(String name) {
        return headers.get(name);
    }

    /**
     * Returns whether the request is {@code multipart/form-data}.
     * @return {@code true} when multipart
     */
    public boolean isMultipart() {
        return multipart;
    }

    /**
     * Returns all multipart form fields.
     * @return the form fields
     */
    public Map<String, String> getFormFields() {
        return data().getFormFields();
    }

    /**
     * Returns a multipart form field value.
     * @param name the name
     * @return the value, or {@code null} when absent
     */
    public String formField(String name) {
        return data().formField(name);
    }

    /**
     * Returns all uploaded files.
     * @return the files
     */
    public List<org.tenonframework.web.UploadedFile> getFiles() {
        return data().getFiles();
    }

    /**
     * Returns uploaded files bound to a form field name.
     * @param name the name
     * @return the files, never {@code null}
     */
    public List<org.tenonframework.web.UploadedFile> getFiles(String name) {
        return data().getFiles(name);
    }

    /**
     * Returns the first uploaded file bound to a form field name.
     * @param name the name
     * @return the file, or {@code null} when absent
     */
    public org.tenonframework.web.UploadedFile getFile(String name) {
        return data().getFile(name);
    }

    /**
     * Returns a request-scoped attribute shared by all request views of this exchange.
     * @param name the attribute name
     * @return the value, or {@code null} when absent
     */
    public Object getAttribute(String name) {
        return attributes.get(name);
    }

    /**
     * Stores a request-scoped attribute shared by all request views of this exchange.
     * @param name the attribute name
     * @param value the value
     */
    public void setAttribute(String name, Object value) {
        attributes.put(name, value);
    }

    /**
     * Deletes temporary files created while parsing this request.
     */
    public void cleanup() {
        if (multipartData != null) {
            multipartData.cleanup();
            multipartData = null;
        }
    }
}
