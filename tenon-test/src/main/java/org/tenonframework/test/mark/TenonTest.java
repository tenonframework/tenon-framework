package org.tenonframework.test.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as a Tenon integration test and configures its component scan packages.
 *
 * @author Tang
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface TenonTest {

    /**
     * Returns the base packages to scan for components.
     * @return the result
     */
    String[] basePackages() default {};

    /**
     * Returns explicit configuration overrides applied while the test context is active.
     * Entries use the {@code key=value} form and follow the same rules as main method arguments.
     * Values override the matching scalar leaves in {@code config.yml}, system properties and
     * environment variables. For example, {@code app.port=19090} changes the configured port.
     * @return the result
     */
    String[] properties() default {};
}
