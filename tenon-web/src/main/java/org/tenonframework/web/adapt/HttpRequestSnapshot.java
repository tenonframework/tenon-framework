package org.tenonframework.web.adapt;

import java.util.Map;

/**
 * Container-neutral view of an incoming HTTP request used to build a {@link RequestContext}.
 *
 * <p>Each server provider adapts its native request object to this interface, so the MVC
 * layer has no dependency on any concrete HTTP container. The raw body is expected to be fully
 * buffered (bounded by the configured maximum request size) before the snapshot is created;
 * multipart parsing remains lazy and is performed by the shared {@link MultipartParser}.</p>
 *
 * @author Tang
 */
public interface HttpRequestSnapshot {

    /** @return the HTTP method name */
    String method();

    /** @return the request URI, including the query string if present */
    String uri();

    /** @return the HTTP protocol version text, for example {@code HTTP/1.1} */
    String protocol();

    /** @return the socket peer address, or {@code null} when unavailable */
    String remoteAddress();

    /**
     * Returns the first value of a request header.
     * @param name the header name, case-insensitive
     * @return the value, or {@code null} when absent
     */
    String header(String name);

    /** @return all request headers as a map; implementations may build it lazily */
    Map<String, String> headers();

    /** @return the buffered raw request body bytes, never {@code null} */
    byte[] bodyBytes();

    /** @return {@code true} when the request is {@code multipart/form-data} */
    boolean isMultipart();
}
