package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Creates the annotated component or {@code @Bean} only when the named configuration
 * properties match.
 *
 * <p>A property is looked up by its dotted path, its normalized alias (dots and dashes
 * replaced by underscores) or the uppercase normalized alias. When {@link #havingValue()}
 * is empty, any value other than {@code false} matches. When {@link #havingValue()} is
 * set, the comparison is case-insensitive.</p>
 *
 * @author Tang
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalOnProperty {

    /**
     * Returns the property names, as an alias of {@link #name()}.
     * @return the result
     */
    String[] value() default {};

    /**
     * Returns the property names to inspect.
     * @return the result
     */
    String[] name() default {};

    /**
     * Returns the expected value. An empty value accepts anything except {@code false}.
     * @return the result
     */
    String havingValue() default "";

    /**
     * Returns whether a missing property should be treated as a match.
     * @return the result
     */
    boolean matchIfMissing() default false;
}
