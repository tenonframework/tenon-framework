package org.tenonframework.web.intercept;

import org.tenonframework.web.Context;
import org.tenonframework.web.route.Route;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Executes the applicable interceptors around a single controller invocation.
 *
 * <p>The chain is built per request: interceptors are filtered by
 * {@link Interceptor#matches(Context, Route)} and sorted by {@link Interceptor#order()}.
 * {@code beforeHandle} runs in forward order and may short-circuit; {@code afterHandle}
 * and {@code finalProcess} run in reverse order over the interceptors that already
 * passed {@code beforeHandle}.</p>
 *
 * @author Tang
 */
public final class InterceptorChain {

    private final List<Interceptor> interceptors;
    private final Context context;
    private final Route route;
    private int applied = 0;

    /**
     * Creates a chain for the current request.
     * @param candidates all registered interceptors
     * @param context the current web context
     * @param route the matched route
     */
    public InterceptorChain(List<Interceptor> candidates, Context context, Route route) {
        this.context = context;
        this.route = route;
        List<Interceptor> applicable = new ArrayList<>();
        for (Interceptor interceptor : candidates) {
            if (interceptor.matches(context, route)) {
                applicable.add(interceptor);
            }
        }
        applicable.sort(Comparator.comparingInt(Interceptor::order));
        this.interceptors = applicable;
    }

    /**
     * Runs beforeHandle in forward order.
     * @return {@code true} when the controller should be invoked, {@code false} on short-circuit
     */
    public boolean beforeHandle() {
        for (Interceptor interceptor : interceptors) {
            applied++;
            if (!interceptor.beforeHandle(context, route)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Runs afterHandle in reverse order, after a successful controller invocation.
     * @param result the controller return value
     */
    public void afterHandle(Object result) {
        for (int i = applied - 1; i >= 0; i--) {
            interceptors.get(i).afterHandle(context, route, result);
        }
    }

    /**
     * Runs finalProcess in reverse order, regardless of success or failure.
     * @param error the thrown error, or {@code null} when clean
     */
    public void finalProcess(Throwable error) {
        for (int i = applied - 1; i >= 0; i--) {
            interceptors.get(i).finalProcess(context, route, error);
        }
    }

    /**
     * Returns the number of interceptors that applied to this request.
     * @return the applied interceptor count
     */
    public int size() {
        return interceptors.size();
    }
}
