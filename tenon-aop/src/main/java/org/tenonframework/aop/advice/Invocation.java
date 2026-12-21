package org.tenonframework.aop.advice;

import java.lang.reflect.Method;

/**
 * Method invocation passed to annotation advices.
 *
 * <p>This is the framework-owned counterpart of the Guice/AOP Alliance invocation, so
 * user advice implementations do not depend on AspectJ or on any application container API.</p>
 *
 * @author Tang
 */
public interface Invocation {

    /**
     * Returns the intercepted method.
     * @return the method
     */
    Method method();

    /**
     * Returns the target instance.
     * @return the target
     */
    Object target();

    /**
     * Returns the current method arguments. Replacing an element mutates the arguments seen
     * by the next advice and by the target method.
     * @return the arguments
     */
    Object[] arguments();

    /**
     * Continues the advice chain with the current arguments.
     * @return the result
     * @throws Throwable when an advice or the target method fails
     */
    Object proceed() throws Throwable;

    /**
     * Continues the advice chain after replacing argument values in place. The array length
     * must match the original method signature because Guice does not support changing arity.
     * @param arguments the replacement arguments
     * @return the result
     * @throws Throwable when an advice or the target method fails
     */
    Object proceed(Object[] arguments) throws Throwable;
}
