package org.tenonframework.web;

import org.tenonframework.web.context.WebContextHolder;

/**
 * Request-scoped web context that groups the current {@link Request} and {@link Response}.
 *
 * <p>An instance is automatically bound to controller method parameters and is also
 * available anywhere on the request thread through {@link #current()}.</p>
 *
 * @author Tang
 */
public interface Context {

    /**
     * Returns the current request.
     * @return the request
     */
    Request request();

    /**
     * Returns the current response.
     * @return the response
     */
    Response response();

    /**
     * Returns the context bound to the current request thread.
     * @return the active context
     * @throws IllegalStateException when no context is active on this thread
     */
    static Context current() {
        return WebContextHolder.current();
    }
}
