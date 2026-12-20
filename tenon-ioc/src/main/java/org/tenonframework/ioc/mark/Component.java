package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as a Tenon-managed component; scope is defined independently by {@code @Singleton} or {@code @RequestScope}.
 *
 * @author Tang
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {

    /**
     * Returns the value of this annotation.
     * @return the result
     */
    String value() default "";
}
