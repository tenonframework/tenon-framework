package org.tenonframework.web.context;

import org.tenonframework.web.Response;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Default {@link Response} implementation collecting status, headers and an optional body.
 *
 * @author Tang
 */
public final class DefaultResponse implements Response {

    private static final int DEFAULT_STATUS = 200;
    private static final int REDIRECT_STATUS = 302;

    private int status = DEFAULT_STATUS;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private final Map<String, String> headersView = Collections.unmodifiableMap(headers);
    private Object body;
    private boolean hasBody;

    /**
     * Returns the response status code.
     * @return the status code
     */
    @Override
    public int status() {
        return status;
    }

    /**
     * Sets the response status code.
     * @param status the status code
     */
    @Override
    public void status(int status) {
        this.status = status;
    }

    /**
     * Sets a response header.
     * @param name the header name
     * @param value the header value
     */
    @Override
    public void header(String name, String value) {
        headers.put(name, value);
    }

    /**
     * Returns a response header.
     * @param name the header name
     * @return the value, or {@code null} when absent
     */
    @Override
    public String header(String name) {
        return headers.get(name);
    }

    /**
     * Returns all response headers.
     * @return the headers
     */
    @Override
    public Map<String, String> headers() {
        return headersView;
    }

    /**
     * Sets an explicit response body, overriding the controller return value.
     * @param body the body
     */
    @Override
    public void body(Object body) {
        this.body = body;
        this.hasBody = true;
    }

    /**
     * Returns the explicit response body.
     * @return the body, or {@code null} when none was set
     */
    @Override
    public Object body() {
        return body;
    }

    /**
     * Returns whether an explicit body was set.
     * @return {@code true} when a body was set
     */
    @Override
    public boolean hasBody() {
        return hasBody;
    }

    /**
     * Configures a redirect response.
     * @param location the target location
     */
    @Override
    public void redirect(String location) {
        this.status = REDIRECT_STATUS;
        this.headers.put("Location", location);
    }
}
