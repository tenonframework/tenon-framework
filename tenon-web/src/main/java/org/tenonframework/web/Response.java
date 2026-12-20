package org.tenonframework.web;

import java.util.Map;

/**
 * Mutable view of the HTTP response, available as an MVC method parameter.
 *
 * <p>Settings applied through this interface are used by the framework when the
 * controller method returns. Explicitly setting a body overrides the method return value.</p>
 *
 * @author Tang
 */
public interface Response {

    /**
     * Returns the response status code.
     * @return the status code
     */
    int status();

    /**
     * Sets the response status code.
     * @param status the status code
     */
    void status(int status);

    /**
     * Returns a response header.
     * @param name the header name
     * @return the value, or {@code null} when absent
     */
    String header(String name);

    /**
     * Sets a response header.
     * @param name the header name
     * @param value the header value
     */
    void header(String name, String value);

    /**
     * Returns all response headers.
     * @return the headers
     */
    Map<String, String> headers();

    /**
     * Sets an explicit response body, overriding the controller return value.
     * @param body the body
     */
    void body(Object body);

    /**
     * Returns the explicit response body.
     * @return the body, or {@code null} when none was set
     */
    Object body();

    /**
     * Returns whether an explicit body was set.
     * @return {@code true} when a body was set
     */
    boolean hasBody();

    /**
     * Configures a redirect response.
     * @param location the target location
     */
    void redirect(String location);
}
