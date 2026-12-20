package org.tenonframework.aop.mark;

import org.tenonframework.aop.tx.Isolation;
import org.tenonframework.aop.tx.Propagation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares transaction semantics for a method or class.
 *
 * @author Tang
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Transactional {

    /**
     * Returns the transaction propagation behavior.
     * @return the result
     */
    Propagation propagation() default Propagation.REQUIRED;

    /**
     * Returns the transaction isolation level.
     * @return the result
     */
    Isolation isolation() default Isolation.DEFAULT;

    /**
     * Returns whether the transaction is read-only.
     * @return the result
     */
    boolean readOnly() default false;
}
