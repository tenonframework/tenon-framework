package org.tenonframework.aop.aspect;

import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.aop.advice.Invocation;
import org.tenonframework.aop.mark.Loggable;
import org.tenonframework.aop.mark.Order;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.util.Arrays;

/**
 * Guice advice that logs method entry, exit, duration and exceptions for {@link Loggable} methods.
 *
 * @author Tang
 */
@Order(30)
public final class LoggingAdvice implements AnnotationAdvice<Loggable> {

    /** Shared stateless instance registered by the AOP module. */
    public static final LoggingAdvice INSTANCE = new LoggingAdvice();

    private static final Log LOG = LogFactory.getLog("org.tenonframework.access");

    private LoggingAdvice() {
    }

    @Override
    public Class<Loggable> annotationType() {
        return Loggable.class;
    }

    @Override
    public Object around(Invocation invocation, Loggable annotation) throws Throwable {
        long start = System.currentTimeMillis();
        String signature = invocation.method().getDeclaringClass().getSimpleName()
                + "." + invocation.method().getName();
        try {
            Object result = invocation.proceed();
            if (LOG.isDebugEnabled()) {
                LOG.debug(signature + " args=" + Arrays.toString(invocation.arguments())
                        + " cost=" + (System.currentTimeMillis() - start) + "ms");
            }
            return result;
        } catch (Throwable t) {
            LOG.error(signature + " failed after " + (System.currentTimeMillis() - start) + "ms", t);
            throw t;
        }
    }

    @Override
    public int order() {
        return 30;
    }
}
