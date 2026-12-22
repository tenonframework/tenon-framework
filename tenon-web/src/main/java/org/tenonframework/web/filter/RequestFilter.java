package org.tenonframework.web.filter;

import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.route.PathMatcher;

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
     * Returns the path matching rule for this filter, or {@code null} to apply to every path.
     *
     * <p>Implementations should build the matcher once and keep it in a field, then return
     * that field from here, so that the pattern set is not rebuilt on every request.</p>
     *
     * @return the path matching rule, or {@code null} when no path restriction applies
     */
    default PathMatcher pathMatcher() {
        return null;
    }

    /**
     * Returns whether this filter applies to the given request.
     *
     * <p>When {@link #pathMatcher()} is non-null the decision is delegated directly to
     * {@link PathMatcher#match(String)} using the request path; otherwise every request applies.
     * Implementations with extra conditions may override this method.</p>
     *
     * @param request the current request
     * @return {@code true} to apply, {@code false} to skip entirely
     */
    default boolean matches(Request request) {
        PathMatcher matcher = pathMatcher();
        if (matcher != null) {
            return matcher.match(request.path());
        }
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
