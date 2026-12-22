package org.tenonframework.web.intercept;

import org.tenonframework.web.Context;
import org.tenonframework.web.route.PathMatcher;
import org.tenonframework.web.route.Route;

/**
 * Interceptor around the controller invocation in the MVC dispatch pipeline.
 *
 * <p>Interceptors are discovered from the IOC container and applied in ascending
 * {@link #order()} order on the request thread. {@link #beforeHandle(Context, Route)}
 * runs forward and may short-circuit the chain by returning {@code false};
 * {@link #afterHandle(Context, Route, Object)} and {@link #finalProcess(Context, Route, Throwable)}
 * run in reverse order, with the latter always executing in a finally block.</p>
 *
 * @author Tang
 */
public interface Interceptor {

    /**
     * Returns the path matching rule for this interceptor, or {@code null} to apply to every path.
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
     * Returns whether this interceptor applies to the given request.
     *
     * <p>When {@link #pathMatcher()} is non-null the decision is delegated directly to
     * {@link PathMatcher#match(String)} using the actual request path from the context;
     * otherwise every request applies. Implementations with extra conditions may override
     * this method.</p>
     *
     * @param context the current web context
     * @param route the matched route
     * @return {@code true} to apply, {@code false} to skip entirely
     */
    default boolean matches(Context context, Route route) {
        PathMatcher matcher = pathMatcher();
        if (matcher != null) {
            return matcher.match(context.request().path());
        }
        return true;
    }

    /**
     * Runs before the controller method.
     * @param context the current web context
     * @param route the matched route
     * @return {@code false} to short-circuit, skipping the controller and remaining interceptors
     */
    default boolean beforeHandle(Context context, Route route) {
        return true;
    }

    /**
     * Runs after the controller method returns successfully.
     * @param context the current web context
     * @param route the matched route
     * @param result the controller return value
     */
    default void afterHandle(Context context, Route route, Object result) {
    }

    /**
     * Runs after the chain, whether it succeeded, short-circuited or failed.
     * @param context the current web context
     * @param route the matched route
     * @param error the thrown error, or {@code null} on a clean execution
     */
    default void finalProcess(Context context, Route route, Throwable error) {
    }

    /**
     * Returns the execution order; lower values run earlier.
     * @return the order value
     */
    default int order() {
        return 0;
    }
}
