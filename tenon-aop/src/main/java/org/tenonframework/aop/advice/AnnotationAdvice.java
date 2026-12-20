package org.tenonframework.aop.advice;

import org.aspectj.lang.ProceedingJoinPoint;

import java.lang.annotation.Annotation;

/**
 * Advice invoked when a method or its declaring class carries the supported annotation.
 *
 * <p>Implementations may be registered as Tenon components or through the standard
 * {@link java.util.ServiceLoader} mechanism. When several advices match one join point they are
 * invoked in ascending {@link #order()} order; each advice must call
 * {@link ProceedingJoinPoint#proceed()} to continue the chain.</p>
 *
 * @param <A> the annotation type handled by this advice
 * @author Tang
 */
public interface AnnotationAdvice<A extends Annotation> {

    /**
     * Returns the annotation type handled by this advice.
     * @return the annotation type
     */
    Class<A> annotationType();

    /**
     * Applies this advice around the matched method execution.
     * @param joinPoint the join point
     * @param annotation the resolved annotation instance
     * @return the advice result
     * @throws Throwable when the advice or the target method fails
     */
    Object around(ProceedingJoinPoint joinPoint, A annotation) throws Throwable;

    /**
     * Returns the relative order of this advice; lower values run first.
     * @return the order
     */
    default int order() {
        return 0;
    }
}
