package org.tenonframework.web.filter;

import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;

/**
 * Filter that runs on the event loop before route matching and before business dispatch.
 *
 * <p>Unlike {@link org.tenonframework.web.intercept.Interceptor}, a request filter sees every
 * request, including those that do not match any route. This makes it suitable for
 * cross-cutting HTTP concerns such as CORS preflight handling, where an {@code OPTIONS} request
 * may have no matching controller route. A filter may short-circuit the request by writing a
 * response and returning {@code false}; otherwise the normal route dispatch continues.</p>
 *
 * <p>Filters are discovered from the IOC container and applied in ascending {@link #order()}.</p>
 *
 * @author Tang
 */
public interface RequestFilter {

    /**
     * Returns whether this filter applies to the given request.
     * @param request the current request
     * @return {@code true} to apply, {@code false} to skip entirely
     */
    default boolean matches(Request request) {
        return true;
    }

    /**
     * Filters the request before routing. Implementations may write a response through
     * {@link Context#response()} (setting status, headers or body) and return {@code false}
     * to stop further processing.
     *
     * @param context the current web context, giving access to {@link Request} and {@link Response}
     * @return {@code true} to continue with route matching, {@code false} to short-circuit
     */
    boolean filter(Context context);

    /**
     * Returns the execution order; lower values run earlier.
     * @return the order value
     */
    default int order() {
        return 0;
    }
}
