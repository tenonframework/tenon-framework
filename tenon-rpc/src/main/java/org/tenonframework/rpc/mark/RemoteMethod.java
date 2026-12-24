package org.tenonframework.rpc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Overrides transport settings for a single remote method.
 *
 * @author Tang
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RemoteMethod {

    /**
     * Returns the remote method name, or an empty string to use the Java method name.
     * @return the method name
     */
    String name() default "";

    /**
     * Returns the per-call timeout in milliseconds, or {@code -1} to use the global setting.
     * @return the timeout in milliseconds
     */
    long timeoutMillis() default -1;

    /**
     * Returns the per-call retry count, or {@code -1} to use the global setting.
     * @return the retry count
     */
    int retries() default -1;
}
