package org.tenonframework.aop.advice;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Generic AspectJ aspect that dispatches annotated method executions to registered advices.
 *
 * <p>The dynamic pointcut checks the method and its target class for annotations with a
 * registered {@link AnnotationAdvice}. No framework class is advised, so the registry and this
 * aspect itself never recurse.</p>
 *
 * @author Tang
 */
@Aspect
public class AnnotationDrivenAspect {

    private static final Map<CacheKey, CacheEntry> CACHE = new ConcurrentHashMap<>();

    /**
     * Matches method executions carrying a supported annotation.
     * @param thisJoinPoint the join point
     * @return {@code true} when an advice is registered
     */
    @Pointcut("execution(* *(..)) && !within(org.tenonframework.aop.advice..*) && if()")
    public static boolean hasAdvice(JoinPoint thisJoinPoint) {
        MethodSignature signature = (MethodSignature) thisJoinPoint.getSignature();
        Method method = signature.getMethod();
        Object target = thisJoinPoint.getTarget();
        if (method == null || target == null) {
            return false;
        }
        return !resolve(method, target.getClass()).isEmpty();
    }

    /**
     * Runs the matched advices as a chain around the original method execution.
     * @param joinPoint the join point
     * @param thisJoinPoint the join point bound by the pointcut
     * @return the result
     * @throws Throwable when an advice or the target method fails
     */
    @Around("hasAdvice(thisJoinPoint)")
    public Object around(ProceedingJoinPoint joinPoint, JoinPoint thisJoinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) thisJoinPoint.getSignature();
        Method method = signature.getMethod();
        Class<?> targetClass = thisJoinPoint.getTarget().getClass();
        List<AnnotationAdviceRegistry.AdviceInvocation> chain = resolve(method, targetClass);
        if (chain.isEmpty()) {
            return joinPoint.proceed();
        }
        return dispatch(joinPoint, chain).proceed();
    }

    /**
     * Resolves advices with a registration-version aware cache.
     * @param method the method
     * @param targetClass the target class
     * @return the resolved advices
     */
    private static List<AnnotationAdviceRegistry.AdviceInvocation> resolve(Method method, Class<?> targetClass) {
        CacheKey key = new CacheKey(method, targetClass);
        long version = AnnotationAdviceRegistry.version();
        CacheEntry entry = CACHE.get(key);
        if (entry == null || entry.version != version) {
            entry = new CacheEntry(version, AnnotationAdviceRegistry.resolve(method, targetClass));
            CACHE.put(key, entry);
        }
        return entry.invocations;
    }

    /**
     * Creates a join point proxy that walks the advice chain on each call to {@code proceed()}.
     * @param original the original join point
     * @param chain the advices to invoke
     * @return the dispatching join point
     */
    private static ProceedingJoinPoint dispatch(ProceedingJoinPoint original,
                                                List<AnnotationAdviceRegistry.AdviceInvocation> chain) {
        AtomicInteger cursor = new AtomicInteger();
        AtomicReference<ProceedingJoinPoint> reference = new AtomicReference<>();
        InvocationHandler handler = (proxy, method, args) -> {
            if ("proceed".equals(method.getName())) {
                if (args == null || args.length == 0) {
                    int index = cursor.getAndIncrement();
                    if (index >= chain.size()) {
                        return original.proceed();
                    }
                    return chain.get(index).invoke(reference.get());
                }
                return original.proceed((Object[]) args[0]);
            }
            try {
                return method.invoke(original, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };
        ProceedingJoinPoint result = (ProceedingJoinPoint) Proxy.newProxyInstance(
                AnnotationDrivenAspect.class.getClassLoader(),
                new Class<?>[]{ProceedingJoinPoint.class}, handler);
        reference.set(result);
        return result;
    }

    /**
     * Cache key made of the method and its target class.
     *
     * @param method the method
     * @param targetClass the target class
     */
    private record CacheKey(Method method, Class<?> targetClass) {
    }

    /**
     * Cache entry holding a snapshot of advices for one registry version.
     *
     * @param version the registry version
     * @param invocations the resolved advices
     */
    private record CacheEntry(long version, List<AnnotationAdviceRegistry.AdviceInvocation> invocations) {
    }
}
