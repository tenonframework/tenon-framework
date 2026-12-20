package org.tenonframework.ioc.scope;

import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.Scope;

/**
 * Guice Scope implementation that stores beans in the current request context.
 *
 * @author Tang
 */
public final class RequestScopeImpl implements Scope {

    /**
     * Returns a provider that resolves instances within the current request scope.
     * @param key the key
     * @param unscoped the unscoped
     * @return the result
     */
    @Override
    public <T> Provider<T> scope(final Key<T> key, final Provider<T> unscoped) {
        return () -> {
            T instance = RequestScopeContext.get(key);
            if (instance == null) {
                instance = unscoped.get();
                RequestScopeContext.put(key, instance);
            }
            return instance;
        };
    }
}
