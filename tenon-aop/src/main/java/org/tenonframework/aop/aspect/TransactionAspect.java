package org.tenonframework.aop.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.tenonframework.context.AppContextHolder;
import org.tenonframework.aop.mark.Order;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.aop.tx.TransactionDefinition;
import org.tenonframework.aop.tx.TransactionManager;
import org.tenonframework.aop.tx.TransactionStatus;

import java.lang.reflect.Method;

/**
 * AspectJ aspect that applies {@code @Transactional} semantics around method execution.
 *
 * @author Tang
 */
@Aspect
@Order(10)
public class TransactionAspect {

    /**
     * Advises the annotated method with cross-cutting behavior.
     * @param pjp the pjp
     * @return the result
     * @throws Throwable if the operation fails
     */
    @Around("@annotation(org.tenonframework.aop.mark.Transactional) || "
            + "@within(org.tenonframework.aop.mark.Transactional)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        Transactional ann = resolveAnnotation(pjp);
        if (ann == null) {
            return pjp.proceed();
        }
        TransactionManager tm = AppContextHolder.get().getBean(TransactionManager.class);
        TransactionDefinition definition = new TransactionDefinition(
                ann.propagation(), ann.isolation(), ann.readOnly());
        TransactionStatus status = tm.getTransaction(definition);
        try {
            Object result = pjp.proceed();
            tm.commit(status);
            return result;
        } catch (Throwable t) {
            tm.rollback(status);
            throw t;
        }
    }

    /**
     * Resolves the annotation from the target method or its declaring class.
     * @param pjp the pjp
     * @return the result
     */
    private Transactional resolveAnnotation(ProceedingJoinPoint pjp) {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        Transactional ann = method.getAnnotation(Transactional.class);
        if (ann != null) {
            return ann;
        }
        return pjp.getTarget().getClass().getAnnotation(Transactional.class);
    }
}
