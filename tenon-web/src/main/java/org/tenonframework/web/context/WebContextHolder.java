package org.tenonframework.web.context;

import org.tenonframework.core.thread.ThreadValue;
import org.tenonframework.web.Context;

/**
 * Holder for the web context of the current request, backed by {@link ThreadValue}.
 *
 * @author Tang
 */
public final class WebContextHolder {

    private static final ThreadValue<Context> CURRENT = ThreadValue.newInstance();

    /**
     * Prevents instantiation of this utility class.
     */
    private WebContextHolder() {
    }

    /**
     * Binds a context to the current scope or thread.
     * @param context the context
     */
    public static void set(Context context) {
        CURRENT.set(context);
    }

    /**
     * Returns the context bound to the current scope or thread.
     * @return the active context
     * @throws IllegalStateException when no context is active
     */
    public static Context current() {
        Context context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("No active Tenon web context on this thread");
        }
        return context;
    }

    /**
     * Removes the context bound to the current scope or thread.
     */
    public static void clear() {
        CURRENT.remove();
    }
}
