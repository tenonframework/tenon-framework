package org.tenonframework.web.intercept;

import org.tenonframework.web.Context;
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
     * Returns whether this interceptor applies to the given request.
     * @param context the current web context
     * @param route the matched route
     * @return {@code true} to apply, {@code false} to skip entirely
     */
    default boolean matches(Context context, Route route) {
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
