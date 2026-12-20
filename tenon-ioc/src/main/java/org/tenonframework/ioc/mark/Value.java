package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects a configuration value or property placeholder into a field or parameter.
 *
 * @author Tang
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Value {

    /**
     * Returns the value of this annotation.
     * @return the result
     */
    String value();
}
