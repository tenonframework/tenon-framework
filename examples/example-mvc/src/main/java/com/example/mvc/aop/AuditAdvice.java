package com.example.mvc.aop;

import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.aop.advice.Invocation;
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
    public Object around(Invocation invocation, Audit annotation) throws Throwable {
        LOG.info("AUDIT enter " + annotation.value() + " "
                + invocation.method().getDeclaringClass().getSimpleName()
                + "." + invocation.method().getName());
        try {
            return invocation.proceed();
        } finally {
            LOG.info("AUDIT exit " + annotation.value());
        }
    }

    @Override
    public int order() {
        return 20;
    }
}
