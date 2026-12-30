package org.tenonframework.aop.aspect;

import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.aop.advice.Invocation;
import org.tenonframework.aop.mark.Order;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.aop.tx.TransactionDefinition;
import org.tenonframework.aop.tx.TransactionManager;
import org.tenonframework.aop.tx.TransactionStatus;
import org.tenonframework.context.AppContextHolder;

/**
 * Guice advice that applies {@link Transactional} semantics around method execution.
 *
 * @author Tang
 */
@Order(10)
public final class TransactionAdvice implements AnnotationAdvice<Transactional> {

    /** Shared stateless instance registered by the AOP module. */
    public static final TransactionAdvice INSTANCE = new TransactionAdvice();

    private TransactionAdvice() {
    }

    @Override
    public Class<Transactional> annotationType() {
        return Transactional.class;
    }

    @Override
    public Object around(Invocation invocation, Transactional annotation) throws Throwable {
        TransactionManager manager = AppContextHolder.get().getBean(TransactionManager.class);
        TransactionDefinition definition = new TransactionDefinition(
                annotation.propagation(), annotation.isolation(), annotation.readOnly());
        TransactionStatus status = manager.getTransaction(definition);
        boolean commitAttempted = false;
        try {
            Object result = invocation.proceed();
            commitAttempted = true;
            manager.commit(status);
            return result;
        } catch (Throwable t) {
            if (!commitAttempted) {
                manager.rollback(status);
            }
            throw t;
        }
    }

    @Override
    public int order() {
        return 10;
    }
}
