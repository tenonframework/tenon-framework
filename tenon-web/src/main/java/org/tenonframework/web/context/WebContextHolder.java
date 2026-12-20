package org.tenonframework.web.context;

import org.tenonframework.web.Context;

/**
 * Thread-local holder for the web context of the current request.
 *
 * @author Tang
 */
public final class WebContextHolder {

    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();

    /**
     * Prevents instantiation of this utility class.
     */
    private WebContextHolder() {
    }

    /**
     * Binds a context to the current thread.
     * @param context the context
     */
    public static void set(Context context) {
        CURRENT.set(context);
    }

    /**
     * Returns the context bound to the current thread.
     * @return the active context
     * @throws IllegalStateException when no context is active on this thread
     */
    public static Context current() {
        Context context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("No active Tenon web context on this thread");
        }
        return context;
    }

    /**
     * Removes the context bound to the current thread.
     */
    public static void clear() {
        CURRENT.remove();
    }
}
