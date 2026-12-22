package org.tenonframework.context;

/**
 * Static volatile holder providing global access to the current (read-only) application context.
 *
 * @author Tang
 */
public final class AppContextHolder {

    private static volatile AppContext context;

    /**
     * Creates a new AppContextHolder.
     */
    private AppContextHolder() {
    }

    /**
     * Sets the value associated with the current context.
     * @param ctx the ctx
     */
    public static void set(AppContext ctx) {
        context = ctx;
    }

    /**
     * Returns the value associated with the current context.
     * @return the result
     */
    public static AppContext get() {
        if (context == null) {
            throw new IllegalStateException("AppContext has not been initialized");
        }
        return context;
    }

    /**
     * Checks whether a value is associated with the current context.
     * @return the result
     */
    public static boolean isPresent() {
        return context != null;
    }

    /**
     * Clears the value associated with the current context.
     */
    public static void clear() {
        context = null;
    }
}
