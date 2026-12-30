package org.tenonframework.aop.advice;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Guice method interceptor that dispatches annotated method executions to registered advices.
 *
 * <p>The advice chain is resolved from annotations on the invoked method and its target class.
 * Every advice receives the same {@link Invocation} object, so calling {@code proceed()} advances
 * through the chain in ascending order and finally invokes the target method.</p>
 *
 * @author Tang
 */
public final class AnnotationAdviceInterceptor implements MethodInterceptor {

    // Keyed by the target class through ClassValue so unloaded plugin classes and their
    // methods can be collected instead of being pinned by a static global cache.
    private static final ClassValue<ConcurrentHashMap<Method, CacheEntry>> CACHE =
            new ClassValue<>() {
                @Override
                protected ConcurrentHashMap<Method, CacheEntry> computeValue(Class<?> type) {
                    return new ConcurrentHashMap<>();
                }
            };

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        Object target = invocation.getThis();
        Method method = invocation.getMethod();
        if (target == null || method == null) {
            return invocation.proceed();
        }
        List<AnnotationAdviceRegistry.AdviceInvocation> chain =
                resolve(method, target.getClass());
        if (chain.isEmpty()) {
            return invocation.proceed();
        }
        return new ChainInvocation(invocation, chain).proceed();
    }

    /**
     * Resolves advices with a registration-version aware cache.
     * @param method the method
     * @param targetClass the target class
     * @return the resolved advices
     */
    private static List<AnnotationAdviceRegistry.AdviceInvocation> resolve(
            Method method, Class<?> targetClass) {
        long version = AnnotationAdviceRegistry.version();
        ConcurrentHashMap<Method, CacheEntry> entries = CACHE.get(targetClass);
        CacheEntry entry = entries.get(method);
        if (entry == null || entry.version != version) {
            entry = new CacheEntry(version, AnnotationAdviceRegistry.resolve(method, targetClass));
            entries.put(method, entry);
        }
        return entry.invocations;
    }

    /**
     * Invocation that walks the advice chain before delegating to the original Guice invocation.
     */
    private static final class ChainInvocation implements Invocation {

        private final MethodInvocation original;
        private final List<AnnotationAdviceRegistry.AdviceInvocation> chain;
        private final AtomicInteger cursor = new AtomicInteger();

        private ChainInvocation(MethodInvocation original,
                                List<AnnotationAdviceRegistry.AdviceInvocation> chain) {
            this.original = original;
            this.chain = chain;
        }

        @Override
        public Method method() {
            return original.getMethod();
        }

        @Override
        public Object target() {
            return original.getThis();
        }

        @Override
        public Object[] arguments() {
            return original.getArguments();
        }

        @Override
        public Object proceed() throws Throwable {
            int index = cursor.getAndIncrement();
            if (index >= chain.size()) {
                return original.proceed();
            }
            return chain.get(index).invoke(this);
        }

        @Override
        public Object proceed(Object[] arguments) throws Throwable {
            if (arguments != null) {
                Object[] current = original.getArguments();
                if (current != null && current.length == arguments.length) {
                    System.arraycopy(arguments, 0, current, 0, arguments.length);
                }
            }
            int index = cursor.getAndIncrement();
            if (index >= chain.size()) {
                return original.proceed();
            }
            return chain.get(index).invoke(this);
        }
    }

    /**
     * Cache entry holding a snapshot of advices for one registry version.
     *
     * @param version the registry version
     * @param invocations the resolved advices
     */
    private record CacheEntry(long version,
                              List<AnnotationAdviceRegistry.AdviceInvocation> invocations) {
    }
}
