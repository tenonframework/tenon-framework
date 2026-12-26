package org.tenonframework.web.adapt;

import org.tenonframework.web.Context;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.Route;
import org.tenonframework.web.validation.ArgumentValidator;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Startup-compiled controller invocation: precompiled argument binders, a direct
 * {@link MethodHandle} spreader, and the interceptor arrays applicable to the route.
 *
 * @author Tang
 */
public final class CompiledRoute {

    private static final Object[] EMPTY_ARGS = new Object[0];

    private final Method method;
    private final Object controller;
    private final ArgumentResolver.ArgumentBinder[] binders;
    private final MethodHandle invoker;
    private final ArgumentValidator validator;
    private final Interceptor[] staticInterceptors;
    private final Interceptor[] dynamicInterceptors;

    /**
     * Compiles a registered route once at startup.
     * @param route the route
     * @param resolver the argument resolver
     * @param validator optional argument validator
     * @param staticInterceptors interceptors applying unconditionally, sorted by order
     * @param dynamicInterceptors request-dependent interceptors, sorted by order
     */
    public CompiledRoute(Route route, ArgumentResolver resolver, ArgumentValidator validator,
                         Interceptor[] staticInterceptors, Interceptor[] dynamicInterceptors) {
        this.method = route.getMethod();
        this.controller = route.getController();
        this.binders = resolver.compile(method);
        this.invoker = compileInvoker(method, controller);
        this.validator = validator;
        this.staticInterceptors = staticInterceptors;
        this.dynamicInterceptors = dynamicInterceptors;
    }

    /**
     * Returns the interceptors that apply unconditionally to this route.
     * @return the static interceptors
     */
    public Interceptor[] staticInterceptors() {
        return staticInterceptors;
    }

    /**
     * Returns the interceptors whose applicability depends on the request.
     * @return the dynamic interceptor candidates
     */
    public Interceptor[] dynamicInterceptors() {
        return dynamicInterceptors;
    }

    /**
     * Binds arguments, validates them and invokes the controller method.
     * @param request the request snapshot
     * @param pathParams the extracted path parameters
     * @param context the current web context
     * @return the controller result, or {@code null} for void methods
     * @throws Throwable any exception thrown by validation or the controller
     */
    public Object invoke(RequestContext request, Map<String, String> pathParams, Context context)
            throws Throwable {
        Object[] args = binders.length == 0 ? EMPTY_ARGS : new Object[binders.length];
        for (int i = 0; i < binders.length; i++) {
            args[i] = binders[i].resolve(request, pathParams, context);
        }
        if (validator != null && validator.supports(controller, method)) {
            validator.validate(context, controller, method, args);
        }
        if (invoker != null) {
            return invoker.invokeExact(args);
        }
        return method.invoke(controller, args);
    }

    private static MethodHandle compileInvoker(Method method, Object controller) {
        try {
            MethodHandle raw;
            try {
                raw = MethodHandles.privateLookupIn(method.getDeclaringClass(), MethodHandles.lookup())
                        .unreflect(method);
            } catch (IllegalAccessException e) {
                method.setAccessible(true);
                raw = MethodHandles.publicLookup().unreflect(method);
            }
            MethodHandle spreader = raw.bindTo(controller)
                    .asSpreader(Object[].class, method.getParameterCount());
            if (method.getReturnType() == void.class) {
                return MethodHandles.filterReturnValue(spreader,
                        MethodHandles.constant(Object.class, null)
                                .asType(MethodType.methodType(Object.class)));
            }
            return spreader.asType(MethodType.methodType(Object.class, Object[].class));
        } catch (Throwable ignored) {
            // Non-public or module-restricted controllers still work through reflection.
            return null;
        }
    }
}
