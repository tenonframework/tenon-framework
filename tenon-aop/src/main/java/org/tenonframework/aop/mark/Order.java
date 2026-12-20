package org.tenonframework.aop.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines the relative order of an aspect or interceptor.
 *
 * @author Tang
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Order {

    /**
     * Returns the value of this annotation.
     * @return the result
     */
    int value() default 0;
}
