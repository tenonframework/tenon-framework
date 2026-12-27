package org.tenonframework.web.adapt;

import org.tenonframework.web.UploadedFile;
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
 * Immutable, container-neutral snapshot of an HTTP request used by the web layer.
 *
 * <p>Multipart parsing is deferred until a form field or file accessor is called, so requests
 * that do not use uploads never create temporary files. The body is decoded to a string only
 * for non-multipart requests.</p>
 *
 * @author Tang
 */
public final class RequestContext {

    private static final byte[] EMPTY_BYTES = new byte[0];

    /** Headers inspected, in order, to resolve the client's real IP address. */
    private static final String[] IP_HEADERS = {
            "X-Forwarded-For", "X-Real-IP", "X-Client-IP", "Proxy-Client-IP",
            "WL-Proxy-Client-IP", "HTTP_CLIENT_IP", "HTTP_X_FORWARDED_FOR"
    };

    private final HttpRequestSnapshot snapshot;
    private final String method;
    private final String path;
    private final String uri;
    private final String protocol;
    private final String contentType;
    private final String remoteAddress;
    private final Map<String, List<String>> queryParams;
    private final byte[] bodyBytes;
    private final boolean multipart;
    private final MultipartConfig multipartConfig;
    private String realIp;
    private boolean realIpResolved;
    private Map<String, String> headers;
    private Map<String, String> cookies;
    private Map<String, Object> attributes;
    private String body;
    private MultipartData multipartData;

    /**
     * Creates a new RequestContext with default multipart settings.
     * @param snapshot the raw request snapshot
     */
    public RequestContext(HttpRequestSnapshot snapshot) {
        this(snapshot, null, new MultipartConfig());
    }

    /**
     * Creates a new RequestContext with default multipart settings.
     * @param snapshot the raw request snapshot
     * @param remoteAddress the client remote address, or {@code null} when unavailable
     */
    public RequestContext(HttpRequestSnapshot snapshot, String remoteAddress) {
        this(snapshot, remoteAddress, new MultipartConfig());
    }

    /**
     * Creates a new RequestContext.
     * @param snapshot the raw request snapshot
     * @param remoteAddress the client remote address, or {@code null} when unavailable
     * @param multipartConfig the multipart upload configuration
     */
    public RequestContext(HttpRequestSnapshot snapshot, String remoteAddress,
                          MultipartConfig multipartConfig) {
        this.snapshot = snapshot;
        this.method = snapshot.method();
        this.uri = snapshot.uri();
        int queryStart = uri.indexOf('?');
        if (queryStart < 0) {
            this.path = uri;
            this.queryParams = Collections.emptyMap();
        } else {
            this.queryParams = parseQueryParams(uri.substring(queryStart + 1));
            this.path = uri.substring(0, queryStart);
        }
        this.protocol = snapshot.protocol();
        this.remoteAddress = remoteAddress == null ? snapshot.remoteAddress() : remoteAddress;
        this.contentType = snapshot.header("Content-Type");
        this.multipart = snapshot.isMultipart();
        byte[] raw = snapshot.bodyBytes();
        this.bodyBytes = raw == null ? EMPTY_BYTES : raw;
        if (this.bodyBytes.length == 0) {
            this.body = "";
        }
        String cookieHeader = snapshot.header("Cookie");
        if (cookieHeader != null && !cookieHeader.isEmpty()) {
            cookies = new LinkedHashMap<>();
            for (String part : cookieHeader.split(";")) {
                int eq = part.indexOf('=');
                if (eq > 0) {
                    cookies.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
                }
            }
        }
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
    }

    /**
     * Parses a URL-encoded query string using UTF-8.
     * @param query the query string without the leading {@code ?}
     * @return the parameter map
     */
    private static Map<String, List<String>> parseQueryParams(String query) {
        if (query.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, List<String>> params = new LinkedHashMap<>();
        int start = 0;
        int length = query.length();
        while (start <= length) {
            int amp = query.indexOf('&', start);
            int end = amp < 0 ? length : amp;
            if (end > start) {
                String pair = query.substring(start, end);
                int eq = pair.indexOf('=');
                String name = decodeQueryPart(eq < 0 ? pair : pair.substring(0, eq));
                String value = eq < 0 ? "" : decodeQueryPart(pair.substring(eq + 1));
                params.computeIfAbsent(name, key -> new java.util.ArrayList<>(1)).add(value);
            }
            if (amp < 0) {
                break;
            }
            start = amp + 1;
        }
        return params;
    }

    /**
     * Decodes a single form-urlencoded component ({@code +} becomes space).
     * @param value the raw component
     * @return the decoded string
     */
    private static String decodeQueryPart(String value) {
        if (value.indexOf('%') < 0 && value.indexOf('+') < 0) {
            return value;
        }
        byte[] bytes = new byte[value.length()];
        int count = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '+') {
                bytes[count++] = ' ';
            } else if (c == '%' && i + 2 < value.length()) {
                int hi = Character.digit(value.charAt(i + 1), 16);
                int lo = Character.digit(value.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    bytes[count++] = (byte) ((hi << 4) | lo);
                    i += 2;
                } else {
                    bytes[count++] = (byte) c;
                }
            } else {
                bytes[count++] = (byte) c;
            }
        }
        return new String(bytes, 0, count, StandardCharsets.UTF_8);
    }

    /**
     * Returns the parsed multipart snapshot, parsing it on first access.
     * @return the multipart data, never {@code null}
     */
    private MultipartData data() {
        if (multipartData == null) {
            multipartData = MultipartParser.parse(bodyBytes, contentType, multipartConfig);
        }
        return multipartData;
    }

    /**
     * Resolves the client's real IP from proxy headers, falling back to the socket address.
     * @return the real IP, or {@code null} when it cannot be determined
     */
    private String resolveRealIp() {
        for (String name : IP_HEADERS) {
            String value = snapshot.header(name);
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

    /** @return the HTTP method of the request */
    public String getMethod() {
        return method;
    }

    /** @return the request path without the query string */
    public String getPath() {
        return path;
    }

    /** @return the full request URI including the query string */
    public String getUri() {
        return uri;
    }

    /** @return the HTTP protocol version text */
    public String getProtocol() {
        return protocol;
    }

    /** @return the Content-Type header value */
    public String getContentType() {
        return contentType;
    }

    /** @return the client remote address */
    public String getRemoteAddress() {
        return remoteAddress;
    }

    /**
     * Returns the client's real IP address, resolved from proxy headers or the socket address.
     * @return the real IP, or {@code null} when it cannot be determined
     */
    public String getRealIp() {
        if (!realIpResolved) {
            realIp = resolveRealIp();
            realIpResolved = true;
        }
        return realIp;
    }

    /** @return all cookies sent with the request */
    public Map<String, String> getCookies() {
        return Collections.unmodifiableMap(cookies == null ? Collections.emptyMap() : cookies);
    }

    /** @return all query parameters */
    public Map<String, List<String>> getQueryParams() {
        return queryParams;
    }

    /** @return all request headers */
    public Map<String, String> getHeaders() {
        if (headers == null) {
            headers = new HashMap<>(snapshot.headers());
        }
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
     * their content is exposed through {@link #getFiles()} and {@link #getFormFields()}.
     * @return the body text
     */
    public String getBody() {
        if (body == null) {
            body = multipart ? "" : new String(bodyBytes, StandardCharsets.UTF_8);
        }
        return body;
    }

    /**
     * Returns the raw request body bytes without decoding to a string.
     * Useful for JSON body binding so that large payloads avoid an extra string allocation.
     * @return the raw body bytes, never {@code null}
     */
    public byte[] getBodyBytes() {
        return bodyBytes;
    }

    /**
     * Returns a fresh input stream over the raw request body bytes.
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
        return snapshot.header(name);
    }

    /** @return {@code true} when the request is {@code multipart/form-data} */
    public boolean isMultipart() {
        return multipart;
    }

    /** @return all multipart form fields */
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

    /** @return all uploaded files */
    public List<UploadedFile> getFiles() {
        return data().getFiles();
    }

    /**
     * Returns uploaded files bound to a form field name.
     * @param name the name
     * @return the files, never {@code null}
     */
    public List<UploadedFile> getFiles(String name) {
        return data().getFiles(name);
    }

    /**
     * Returns the first uploaded file bound to a form field name.
     * @param name the name
     * @return the file, or {@code null} when absent
     */
    public UploadedFile getFile(String name) {
        return data().getFile(name);
    }

    /**
     * Returns a request-scoped attribute shared by all request views of this exchange.
     * @param name the attribute name
     * @return the value, or {@code null} when absent
     */
    public Object getAttribute(String name) {
        Map<String, Object> map = attributes;
        return map == null ? null : map.get(name);
    }

    /**
     * Stores a request-scoped attribute shared by all request views of this exchange.
     * @param name the attribute name
     * @param value the value
     */
    public void setAttribute(String name, Object value) {
        if (attributes == null) {
            attributes = new HashMap<>();
        }
        attributes.put(name, value);
    }

    /** Deletes temporary files created while parsing this request. */
    public void cleanup() {
        if (multipartData != null) {
            multipartData.cleanup();
            multipartData = null;
        }
    }
}
