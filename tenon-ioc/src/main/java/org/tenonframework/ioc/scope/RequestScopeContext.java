package org.tenonframework.ioc.scope;

import org.tenonframework.core.thread.ThreadValue;

import java.util.HashMap;
import java.util.Map;

/**
 * Store holding request-scoped bean instances for the current request, backed by
 * {@link ThreadValue}.
 *
 * @author Tang
 */
public final class RequestScopeContext {

    private static final ThreadValue<Map<com.google.inject.Key<?>, Object>> HOLDER =
            ThreadValue.withInitial(HashMap::new);

    /**
     * Creates a new RequestScopeContext.
     */
    private RequestScopeContext() {
    }

    /**
     * Starts a new request scope in the current scope or thread.
     */
    public static void begin() {
        HOLDER.set(new HashMap<>());
    }

    /**
     * Ends the current request scope and removes its state.
     */
    public static void end() {
        HOLDER.remove();
    }

    /**
     * Returns the value associated with the current context.
     * @param key the key
     * @return the result
     */
    @SuppressWarnings("unchecked")
    public static <T> T get(com.google.inject.Key<T> key) {
        return (T) HOLDER.get().get(key);
    }

    /**
     * Stores a bean instance in the current request scope.
     * @param key the key
     * @param instance the instance
     */
    public static <T> void put(com.google.inject.Key<T> key, T instance) {
        HOLDER.get().put(key, instance);
    }
}
