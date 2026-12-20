package org.tenonframework.aop.aspect;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.tenonframework.aop.mark.Order;
import org.tenonframework.aop.mark.RequiresRole;

import java.lang.reflect.Method;

/**
 * AspectJ aspect that enforces {@code @RequiresRole} checks before method execution.
 *
 * @author Tang
 */
@Aspect
@Order(5)
public class SecurityAspect {

    /**
     * Enforces role-based access control before method execution.
     * @param joinPoint the joinPoint
     */
    @Before("@annotation(org.tenonframework.aop.mark.RequiresRole) || "
            + "@within(org.tenonframework.aop.mark.RequiresRole)")
    public void check(JoinPoint joinPoint) {
        SecurityContext.Subject subject = SecurityContext.getSubject();
        if (subject == null) {
            throw new AccessDeniedException("No authenticated subject in context");
        }

        RequiresRole ann = resolveAnnotation(joinPoint);
        if (ann == null) {
            return;
        }
        for (String role : ann.value()) {
            if (!subject.hasRole(role)) {
                throw new AccessDeniedException(
                        "Subject '" + subject.getName() + "' lacks role '" + role + "'");
            }
        }
    }

    /**
     * Resolves the annotation from the target method or its declaring class.
     * @param joinPoint the joinPoint
     * @return the result
     */
    private RequiresRole resolveAnnotation(JoinPoint joinPoint) {
        MethodSignature sig = (MethodSignature) joinPoint.getSignature();
        Method method = sig.getMethod();
        RequiresRole ann = method.getAnnotation(RequiresRole.class);
        if (ann != null) {
            return ann;
        }
        return joinPoint.getTarget().getClass().getAnnotation(RequiresRole.class);
    }
}
