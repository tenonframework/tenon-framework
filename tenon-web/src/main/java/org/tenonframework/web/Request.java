package org.tenonframework.web;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Read-only view of the active HTTP request, available as an MVC method parameter.
 *
 * @author Tang
 */
public interface Request {

    /**
     * Returns the HTTP method.
     * @return the method name
     */
    String method();

    /**
     * Returns the request path without the query string.
     * @return the path
     */
    String path();

    /**
     * Returns the full request URI including the query string.
     * @return the URI
     */
    String uri();

    /**
     * Returns the HTTP protocol version text, such as {@code HTTP/1.1}.
     * @return the protocol version
     */
    String protocol();

    /**
     * Returns the Content-Type header value.
     * @return the content type, or {@code null} when absent
     */
    String contentType();

    /**
     * Returns the client remote address.
     * @return the remote address, or {@code null} when unavailable
     */
    String remoteAddress();

    /**
     * Returns the client's real IP address, resolved from proxy headers such as
     * {@code X-Forwarded-For} and {@code X-Real-IP}, falling back to the socket address.
     * @return the real IP, or {@code null} when unavailable
     */
    String realIp();

    /**
     * Returns whether this is a GET request.
     * @return {@code true} for GET
     */
    default boolean isGet() {
        return "GET".equalsIgnoreCase(method());
    }

    /**
     * Returns whether this is a POST request.
     * @return {@code true} for POST
     */
    default boolean isPost() {
        return "POST".equalsIgnoreCase(method());
    }

    /**
     * Returns the first value of a query parameter.
     * @param name the parameter name
     * @return the value, or {@code null} when absent
     */
    String query(String name);

    /**
     * Returns all query parameters.
     * @return the query parameters
     */
    Map<String, List<String>> queryParams();

    /**
     * Returns the value of a request header.
     * @param name the header name
     * @return the value, or {@code null} when absent
     */
    String header(String name);

    /**
     * Returns all request headers.
     * @return the headers
     */
    Map<String, String> headers();

    /**
     * Returns all cookies sent with the request.
     * @return the cookies
     */
    Map<String, String> cookies();

    /**
     * Returns whether this is a {@code multipart/form-data} request.
     * @return {@code true} when multipart
     */
    boolean isMultipart();

    /**
     * Returns all multipart form fields.
     * @return the form fields
     */
    Map<String, String> formFields();

    /**
     * Returns a multipart form field value.
     * @param name the field name
     * @return the value, or {@code null} when absent
     */
    String formField(String name);

    /**
     * Returns all uploaded files.
     * @return the uploaded files
     */
    List<UploadedFile> files();

    /**
     * Returns uploaded files bound to a form field name.
     * @param name the field name
     * @return the files, never {@code null}
     */
    List<UploadedFile> files(String name);

    /**
     * Returns the first uploaded file bound to a form field name.
     * @param name the field name
     * @return the file, or {@code null} when absent
     */
    UploadedFile file(String name);

    /**
     * Returns the value of a path template parameter.
     * @param name the parameter name
     * @return the value, or {@code null} when absent
     */
    String pathParam(String name);

    /**
     * Returns the raw request body.
     * @return the body
     */
    String body();

    /**
     * Returns an input stream over the raw request body bytes.
     * Each call returns a fresh stream, so the body can be read repeatedly.
     * @return the body stream, never {@code null}
     */
    InputStream stream();

    /**
     * Returns a request-scoped attribute.
     * @param name the attribute name
     * @return the attribute, or {@code null} when absent
     */
    Object attribute(String name);

    /**
     * Stores a request-scoped attribute.
     * @param name the attribute name
     * @param value the attribute value
     */
    void setAttribute(String name, Object value);
}
