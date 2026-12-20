package org.tenonframework.web.context;

import org.tenonframework.web.Request;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.adapt.RequestContext;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Default {@link Request} implementation backed by the Netty request snapshot.
 *
 * @author Tang
 */
public final class DefaultRequest implements Request {

    private final RequestContext delegate;
    private final Map<String, String> pathParams;
    private final Map<String, Object> attributes = new HashMap<>();

    /**
     * Creates a new DefaultRequest.
     * @param delegate the delegate
     * @param pathParams the pathParams
     */
    public DefaultRequest(RequestContext delegate, Map<String, String> pathParams) {
        this.delegate = delegate;
        this.pathParams = pathParams == null ? Collections.emptyMap() : pathParams;
    }

    /**
     * Returns the HTTP method.
     * @return the method name
     */
    @Override
    public String method() {
        return delegate.getMethod();
    }

    /**
     * Returns the request path without the query string.
     * @return the path
     */
    @Override
    public String path() {
        return delegate.getPath();
    }

    /**
     * Returns the full request URI including the query string.
     * @return the URI
     */
    @Override
    public String uri() {
        return delegate.getUri();
    }

    /**
     * Returns the HTTP protocol version text.
     * @return the protocol version
     */
    @Override
    public String protocol() {
        return delegate.getProtocol();
    }

    /**
     * Returns the Content-Type header value.
     * @return the content type, or {@code null} when absent
     */
    @Override
    public String contentType() {
        return delegate.getContentType();
    }

    /**
     * Returns the client remote address.
     * @return the remote address, or {@code null} when unavailable
     */
    @Override
    public String remoteAddress() {
        return delegate.getRemoteAddress();
    }

    /**
     * Returns the client's real IP address.
     * @return the real IP, or {@code null} when unavailable
     */
    @Override
    public String realIp() {
        return delegate.getRealIp();
    }

    /**
     * Returns the first value of a query parameter.
     * @param name the parameter name
     * @return the value, or {@code null} when absent
     */
    @Override
    public String query(String name) {
        return delegate.query(name);
    }

    /**
     * Returns all query parameters.
     * @return the query parameters
     */
    @Override
    public Map<String, List<String>> queryParams() {
        return delegate.getQueryParams();
    }

    /**
     * Returns the value of a request header.
     * @param name the header name
     * @return the value, or {@code null} when absent
     */
    @Override
    public String header(String name) {
        return delegate.header(name);
    }

    /**
     * Returns all request headers.
     * @return the headers
     */
    @Override
    public Map<String, String> headers() {
        return delegate.getHeaders();
    }

    /**
     * Returns all cookies sent with the request.
     * @return the cookies
     */
    @Override
    public Map<String, String> cookies() {
        return delegate.getCookies();
    }

    /**
     * Returns whether this is a multipart request.
     * @return {@code true} when multipart
     */
    @Override
    public boolean isMultipart() {
        return delegate.isMultipart();
    }

    /**
     * Returns all multipart form fields.
     * @return the form fields
     */
    @Override
    public Map<String, String> formFields() {
        return delegate.getFormFields();
    }

    /**
     * Returns a multipart form field value.
     * @param name the field name
     * @return the value, or {@code null} when absent
     */
    @Override
    public String formField(String name) {
        return delegate.formField(name);
    }

    /**
     * Returns all uploaded files.
     * @return the uploaded files
     */
    @Override
    public List<UploadedFile> files() {
        return delegate.getFiles();
    }

    /**
     * Returns uploaded files bound to a form field name.
     * @param name the field name
     * @return the files, never {@code null}
     */
    @Override
    public List<UploadedFile> files(String name) {
        return delegate.getFiles(name);
    }

    /**
     * Returns the first uploaded file bound to a form field name.
     * @param name the field name
     * @return the file, or {@code null} when absent
     */
    @Override
    public UploadedFile file(String name) {
        return delegate.getFile(name);
    }

    /**
     * Returns the value of a path template parameter.
     * @param name the parameter name
     * @return the value, or {@code null} when absent
     */
    @Override
    public String pathParam(String name) {
        return pathParams.get(name);
    }

    /**
     * Returns the raw request body.
     * @return the body
     */
    @Override
    public String body() {
        return delegate.getBody();
    }

    /**
     * Returns a fresh input stream over the raw request body bytes.
     * @return the body stream, never {@code null}
     */
    @Override
    public InputStream stream() {
        return delegate.getBodyStream();
    }

    /**
     * Returns a request-scoped attribute.
     * @param name the attribute name
     * @return the attribute, or {@code null} when absent
     */
    @Override
    public Object attribute(String name) {
        return attributes.get(name);
    }

    /**
     * Stores a request-scoped attribute.
     * @param name the attribute name
     * @param value the attribute value
     */
    @Override
    public void setAttribute(String name, Object value) {
        attributes.put(name, value);
    }
}
