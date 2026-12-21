package org.tenonframework.aop.aspect;

import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.aop.advice.Invocation;
import org.tenonframework.aop.mark.Order;
import org.tenonframework.aop.mark.RequiresRole;

/**
 * Guice advice that enforces {@link RequiresRole} before method execution.
 *
 * @author Tang
 */
@Order(5)
public final class SecurityAdvice implements AnnotationAdvice<RequiresRole> {

    /** Shared stateless instance registered by the AOP module. */
    public static final SecurityAdvice INSTANCE = new SecurityAdvice();

    private SecurityAdvice() {
    }

    @Override
    public Class<RequiresRole> annotationType() {
        return RequiresRole.class;
    }

    @Override
    public Object around(Invocation invocation, RequiresRole annotation) throws Throwable {
        SecurityContext.Subject subject = SecurityContext.getSubject();
        if (subject == null) {
            throw new AccessDeniedException("No authenticated subject in context");
        }
        for (String role : annotation.value()) {
            if (!subject.hasRole(role)) {
                throw new AccessDeniedException(
                        "Subject '" + subject.getName() + "' lacks role '" + role + "'");
            }
        }
        return invocation.proceed();
    }

    @Override
    public int order() {
        return 5;
    }
}
