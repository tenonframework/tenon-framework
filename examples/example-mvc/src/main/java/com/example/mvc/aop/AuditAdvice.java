package com.example.mvc.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Component;

/**
 * Example advice for the custom {@link Audit} annotation.
 *
 * @author Tang
 */
@Component("auditAdvice")
public class AuditAdvice implements AnnotationAdvice<Audit> {

    private static final Log LOG = LogFactory.getLog(AuditAdvice.class);

    @Override
    public Class<Audit> annotationType() {
        return Audit.class;
    }

    @Override
    public Object around(ProceedingJoinPoint joinPoint, Audit annotation) throws Throwable {
        LOG.info("AUDIT enter " + annotation.value() + " " + joinPoint.getSignature().toShortString());
        try {
            return joinPoint.proceed();
        } finally {
            LOG.info("AUDIT exit " + annotation.value());
        }
    }

    @Override
    public int order() {
        return 20;
    }
}
