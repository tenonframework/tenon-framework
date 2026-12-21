package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Creates the annotated component or {@code @Bean} only when the specified beans are
 * not registered in the container.
 *
 * <p>When no type or name is declared, the annotated class or the {@code @Bean} method
 * return type is used. All declared types and names must be absent.</p>
 *
 * @author Tang
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalOnMissingBean {

    /**
     * Returns the bean types that must be absent, as an alias of {@link #value()}.
     * @return the result
     */
    Class<?>[] value() default {};

    /**
     * Returns the bean names that must be absent.
     * @return the result
     */
    String[] name() default {};
}
