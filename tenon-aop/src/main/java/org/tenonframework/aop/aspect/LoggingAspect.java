package org.tenonframework.aop.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.aop.mark.Order;

import java.util.Arrays;

/**
 * AspectJ aspect that logs method invocations annotated with {@code @Loggable}.
 *
 * @author Tang
 */
@Aspect
@Order(30)
public class LoggingAspect {

    private static final Log LOG = LogFactory.getLog("org.tenonframework.access");

    /**
     * Advises the annotated method with cross-cutting behavior.
     * @param pjp the pjp
     * @return the result
     * @throws Throwable if the operation fails
     */
    @Around("@annotation(org.tenonframework.aop.mark.Loggable) || "
            + "@within(org.tenonframework.aop.mark.Loggable)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        String signature = pjp.getSignature().toShortString();
        try {
            Object result = pjp.proceed();
            if (LOG.isDebugEnabled()) {
                LOG.debug(signature + " args=" + Arrays.toString(pjp.getArgs())
                        + " cost=" + (System.currentTimeMillis() - start) + "ms");
            }
            return result;
        } catch (Throwable t) {
            LOG.error(signature + " failed after " + (System.currentTimeMillis() - start) + "ms", t);
            throw t;
        }
    }
}
