package org.tenonframework.aop.advice;

import org.aspectj.lang.ProceedingJoinPoint;
import org.tenonframework.context.AppContextHolder;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Registry of annotation advices used by {@link AnnotationDrivenAspect}.
 *
 * <p>Advices are discovered lazily from the Tenon container and from {@link ServiceLoader}.
 * Registration is idempotent and thread safe.</p>
 *
 * @author Tang
 */
public final class AnnotationAdviceRegistry {

    private static final Log LOG = LogFactory.getLog(AnnotationAdviceRegistry.class);

    private static final Map<Class<? extends Annotation>, CopyOnWriteArrayList<AnnotationAdvice<?>>> ADVICES =
            new ConcurrentHashMap<>();
    private static final Set<AnnotationAdvice<?>> REGISTERED =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final AtomicLong VERSION = new AtomicLong();
    private static final AtomicBoolean SERVICE_LOADED = new AtomicBoolean();
    private static final AtomicBoolean CONTEXT_SCANNED = new AtomicBoolean();

    /**
     * Creates a new AnnotationAdviceRegistry.
     */
    private AnnotationAdviceRegistry() {
    }

    /**
     * Registers an advice. Duplicate registrations are ignored.
     * @param advice the advice
     */
    public static void register(AnnotationAdvice<?> advice) {
        if (advice == null || advice.annotationType() == null) {
            throw new IllegalArgumentException("Advice and its annotation type must not be null");
        }
        if (REGISTERED.add(advice)) {
            ADVICES.computeIfAbsent(advice.annotationType(), key -> new CopyOnWriteArrayList<>()).add(advice);
            VERSION.incrementAndGet();
        }
    }

    /**
     * Removes a previously registered advice.
     * @param advice the advice
     */
    public static void unregister(AnnotationAdvice<?> advice) {
        if (advice == null || !REGISTERED.remove(advice)) {
            return;
        }
        CopyOnWriteArrayList<AnnotationAdvice<?>> list = ADVICES.get(advice.annotationType());
        if (list != null) {
            list.remove(advice);
            if (list.isEmpty()) {
                ADVICES.remove(advice.annotationType(), list);
            }
        }
        VERSION.incrementAndGet();
    }

    /**
     * Removes every registered advice.
     */
    public static void clear() {
        ADVICES.clear();
        REGISTERED.clear();
        VERSION.incrementAndGet();
    }

    /**
     * Returns the current registration version, used to invalidate resolved advice caches.
     * @return the version
     */
    public static long version() {
        return VERSION.get();
    }

    /**
     * Checks whether any registered advice matches the given method or its target class.
     * @param method the method
     * @param targetClass the target class
     * @return {@code true} when at least one advice matches
     */
    public static boolean hasAdvice(Method method, Class<?> targetClass) {
        if (method == null || targetClass == null) {
            return false;
        }
        discover();
        for (Annotation annotation : collectAnnotations(method, targetClass)) {
            if (ADVICES.containsKey(annotation.annotationType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves all advices matching the given method or its target class, in execution order.
     * @param method the method
     * @param targetClass the target class
     * @return the resolved invocations
     */
    public static List<AdviceInvocation> resolve(Method method, Class<?> targetClass) {
        discover();
        List<AdviceInvocation> result = new ArrayList<>();
        for (Annotation annotation : collectAnnotations(method, targetClass)) {
            List<AnnotationAdvice<?>> candidates = ADVICES.get(annotation.annotationType());
            if (candidates == null) {
                continue;
            }
            for (AnnotationAdvice<?> advice : candidates) {
                result.add(new AdviceInvocation(castAdvice(advice), annotation, advice.order()));
            }
        }
        result.sort(Comparator.comparingInt(AdviceInvocation::order));
        return result;
    }

    /**
     * Casts an advice to the raw invocation type.
     * @param advice the advice
     * @return the cast advice
     */
    @SuppressWarnings("unchecked")
    private static AnnotationAdvice<Annotation> castAdvice(AnnotationAdvice<?> advice) {
        return (AnnotationAdvice<Annotation>) advice;
    }

    /**
     * Collects annotations declared on the method and on the target class.
     * @param method the method
     * @param targetClass the target class
     * @return the annotations
     */
    private static List<Annotation> collectAnnotations(Method method, Class<?> targetClass) {
        Set<Annotation> found = new LinkedHashSet<>();
        Collections.addAll(found, method.getAnnotations());
        Method targetMethod = resolveTargetMethod(method, targetClass);
        if (targetMethod != null && !targetMethod.equals(method)) {
            Collections.addAll(found, targetMethod.getAnnotations());
        }
        Collections.addAll(found, targetClass.getAnnotations());
        return new ArrayList<>(found);
    }

    /**
     * Resolves the method declared on the target class when the signature comes from an interface.
     * @param method the method
     * @param targetClass the target class
     * @return the resolved method, or {@code null} when not found
     */
    private static Method resolveTargetMethod(Method method, Class<?> targetClass) {
        try {
            return targetClass.getMethod(method.getName(), method.getParameterTypes());
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Discovers advices from ServiceLoader and the Tenon container, once each.
     */
    private static void discover() {
        if (SERVICE_LOADED.compareAndSet(false, true)) {
            try {
                for (AnnotationAdvice<?> advice : ServiceLoader.load(AnnotationAdvice.class)) {
                    register(advice);
                }
            } catch (Throwable t) {
                LOG.warn("Failed to load annotation advices from ServiceLoader: " + t.getMessage());
            }
        }
        if (!CONTEXT_SCANNED.get() && AppContextHolder.isPresent()
                && CONTEXT_SCANNED.compareAndSet(false, true)) {
            try {
                for (AnnotationAdvice<?> advice
                        : AppContextHolder.get().getBeansOfType(AnnotationAdvice.class)) {
                    register(advice);
                }
            } catch (Throwable t) {
                LOG.warn("Failed to load annotation advices from AppContext: " + t.getMessage());
            }
        }
    }

    /**
     * A resolved advice together with the annotation instance that selected it.
     *
     * @author Tang
     */
    public static final class AdviceInvocation {

        private final AnnotationAdvice<Annotation> advice;
        private final Annotation annotation;
        private final int order;

        /**
         * Creates a new AdviceInvocation.
         * @param advice the advice
         * @param annotation the annotation
         * @param order the order
         */
        private AdviceInvocation(AnnotationAdvice<Annotation> advice, Annotation annotation, int order) {
            this.advice = advice;
            this.annotation = annotation;
            this.order = order;
        }

        /**
         * Returns the execution order.
         * @return the order
         */
        public int order() {
            return order;
        }

        /**
         * Invokes the advice around the given join point.
         * @param joinPoint the join point
         * @return the result
         * @throws Throwable when the advice or target method fails
         */
        public Object invoke(ProceedingJoinPoint joinPoint) throws Throwable {
            return advice.around(joinPoint, annotation);
        }
    }
}
