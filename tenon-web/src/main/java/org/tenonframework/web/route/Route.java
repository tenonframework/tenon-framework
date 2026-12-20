package org.tenonframework.web.route;

import java.lang.reflect.Method;

/**
 * Immutable description of a registered route: HTTP verb, path, controller instance, and target method.
 *
 * @author Tang
 */
public final class Route {

    private final String httpMethod;
    private final String path;
    private final Object controller;
    private final Method method;
    private final String[] segments;

    /**
     * Creates a new Route.
     * @param httpMethod the httpMethod
     * @param path the path
     * @param controller the controller
     * @param method the method
     * @param segments the segments
     */
    public Route(String httpMethod, String path, Object controller, Method method, String[] segments) {
        this.httpMethod = httpMethod;
        this.path = path;
        this.controller = controller;
        this.method = method;
        this.segments = segments;
    }

    /**
     * Returns the http Method.
     * @return the result
     */
    public String getHttpMethod() {
        return httpMethod;
    }

    /**
     * Returns the request path.
     * @return the result
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns the controller instance associated with this route.
     * @return the result
     */
    public Object getController() {
        return controller;
    }

    /**
     * Returns the HTTP method of the request.
     * @return the result
     */
    public Method getMethod() {
        return method;
    }

    /**
     * Returns the path segments of this route.
     * @return the result
     */
    public String[] getSegments() {
        return segments;
    }
}
