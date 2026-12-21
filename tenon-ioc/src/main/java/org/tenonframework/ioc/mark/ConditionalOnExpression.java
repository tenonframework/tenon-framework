package org.tenonframework.ioc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Creates the annotated component or {@code @Bean} only when all supplied Aviator
 * expressions evaluate to true.
 *
 * <p>The expression environment contains nested configuration sections such as {@code app},
 * normalized scalar aliases such as {@code app_env} and {@code APP_ENV}, and all resolved
 * {@code ${...}} placeholders from the configuration file.</p>
 *
 * @author Tang
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalOnExpression {

    /**
     * Returns the Aviator expressions to evaluate.
     * @return the result
     */
    String[] value();
}
