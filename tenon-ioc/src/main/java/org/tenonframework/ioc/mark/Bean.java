package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a factory method whose result is registered as a container-managed bean.
 *
 * <p>The declaring class must be a Tenon component, typically annotated with {@code @Config}.
 * Method parameters are resolved from the injector, or from {@code @Value} when present.
 * Use {@code @ConditionalOnProperty}, {@code @ConditionalOnBean},
 * {@code @ConditionalOnMissingBean} or {@code @ConditionalOnExpression} to create the bean
 * only when the declared conditions match.</p>
 *
 * @author Tang
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Bean {

    /**
     * Returns the value of this annotation.
     * @return the result
     */
    String value() default "";
}
