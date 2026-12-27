package org.tenonframework.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.tenonframework.web.adapt.HttpRequestSnapshot;
import org.tenonframework.web.adapt.StreamBody;

import java.util.Map;

/**
 * Container-neutral HTTP exchange: combines a raw request snapshot with response operations.
 *
 * <p>Each provider implements this interface on top of its native request/response objects.
 * Exactly one write method is called per exchange, and {@link #close()} is always called once
 * afterwards to release native resources or complete container-managed async handling. For
 * providers that hand responses to a separate business thread (Undertow, Tomcat), the exchange
 * must be marked asynchronous before returning from the container handler so {@link #close()}
 * runs on the thread that finishes the response.</p>
 *
 * @author Tang
 */
public interface HttpExchange extends HttpRequestSnapshot {

    /**
     * Writes a response by serializing {@code body} as JSON.
     * @param mapper the configured object mapper
     * @param status the HTTP status code
     * @param body the response body object
     * @param headers additional response headers
     */
    void writeJson(ObjectMapper mapper, int status, Object body, Map<String, String> headers);

    /**
     * Writes raw bytes with an explicit content type and optional download filename.
     * @param status the HTTP status code
     * @param headers additional response headers
     * @param contentType the content type
     * @param bytes the raw bytes
     * @param filename download file name, or {@code null} to serve inline
     */
    void writeRaw(int status, Map<String, String> headers, String contentType, byte[] bytes,
                  String filename);

    /**
     * Writes a streamed body without buffering the entire payload.
     * @param status the HTTP status code
     * @param headers additional response headers
     * @param body the stream body
     */
    void writeStream(int status, Map<String, String> headers, StreamBody body);

    /**
     * Writes a response with no body, carrying only status and headers.
     * @param status the HTTP status code
     * @param headers additional response headers
     */
    void writeEmpty(int status, Map<String, String> headers);

    /** Releases this exchange's native resources and completes the response if needed. */
    void close();
}
