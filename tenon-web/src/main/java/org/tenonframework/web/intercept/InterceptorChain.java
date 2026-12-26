package org.tenonframework.web.intercept;

import org.tenonframework.web.Context;
import org.tenonframework.web.route.Route;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Executes the applicable interceptors around a single controller invocation.
 *
 * <p>Interceptors are filtered by {@link Interceptor#matches(Context, Route)} and ordered by
 * {@link Interceptor#order()}. {@code beforeHandle} runs in forward order and may short-circuit;
 * {@code afterHandle} and {@code finalProcess} run in reverse order over the interceptors that
 * already passed {@code beforeHandle}.</p>
 *
 * <p>For hot paths, {@link #compileStatic} and {@link #compileDynamic} split interceptors once
 * at startup so that per-request chains need neither sorting nor list allocation.</p>
 *
 * @author Tang
 */
public final class InterceptorChain {

    private final Interceptor[] interceptors;
    private final Context context;
    private final Route route;
    private int applied = 0;

    /**
     * Creates a chain for the current request using startup-compiled interceptor arrays.
     * @param staticInterceptors interceptors that apply unconditionally, already sorted by order
     * @param dynamicCandidates interceptors whose applicability depends on the request, sorted by order
     * @param context the current web context
     * @param route the matched route
     */
    public InterceptorChain(Interceptor[] staticInterceptors, Interceptor[] dynamicCandidates,
                            Context context, Route route) {
        this.context = context;
        this.route = route;
        if (dynamicCandidates.length == 0) {
            this.interceptors = staticInterceptors;
            return;
        }
        Interceptor[] combined = new Interceptor[staticInterceptors.length + dynamicCandidates.length];
        System.arraycopy(staticInterceptors, 0, combined, 0, staticInterceptors.length);
        int count = staticInterceptors.length;
        for (Interceptor candidate : dynamicCandidates) {
            if (candidate.matches(context, route)) {
                combined[count++] = candidate;
            }
        }
        this.interceptors = count == combined.length ? combined : Arrays.copyOf(combined, count);
    }

    /**
     * Creates a chain for the current request from all registered interceptors.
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
        this.interceptors = applicable.toArray(new Interceptor[0]);
    }

    /**
     * Returns interceptors that use the default {@code matches} implementation with no
     * path matcher, so they apply to every route. The input must already be sorted by order.
     * @param sorted interceptors sorted by ascending order
     * @return the unconditional interceptors
     */
    public static Interceptor[] compileStatic(List<Interceptor> sorted) {
        List<Interceptor> staticChain = new ArrayList<>();
        for (Interceptor interceptor : sorted) {
            if (!overridesMatches(interceptor.getClass()) && interceptor.pathMatcher() == null) {
                staticChain.add(interceptor);
            }
        }
        return staticChain.toArray(new Interceptor[0]);
    }

    /**
     * Returns interceptors whose applicability must be evaluated per request.
     * The input must already be sorted by order.
     * @param sorted interceptors sorted by ascending order
     * @return the conditional interceptors
     */
    public static Interceptor[] compileDynamic(List<Interceptor> sorted) {
        List<Interceptor> dynamic = new ArrayList<>();
        for (Interceptor interceptor : sorted) {
            if (overridesMatches(interceptor.getClass()) || interceptor.pathMatcher() != null) {
                dynamic.add(interceptor);
            }
        }
        return dynamic.toArray(new Interceptor[0]);
    }

    private static boolean overridesMatches(Class<?> type) {
        try {
            Method method = type.getMethod("matches", Context.class, Route.class);
            return !Interceptor.class.equals(method.getDeclaringClass());
        } catch (NoSuchMethodException e) {
            return true;
        }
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
            interceptors[i].afterHandle(context, route, result);
        }
    }

    /**
     * Runs finalProcess in reverse order, regardless of success or failure.
     * @param error the thrown error, or {@code null} when clean
     */
    public void finalProcess(Throwable error) {
        for (int i = applied - 1; i >= 0; i--) {
            interceptors[i].finalProcess(context, route, error);
        }
    }

    /**
     * Returns the number of interceptors that applied to this request.
     * @return the applied interceptor count
     */
    public int size() {
        return interceptors.length;
    }
}
