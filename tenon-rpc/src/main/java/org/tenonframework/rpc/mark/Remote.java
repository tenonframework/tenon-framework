package org.tenonframework.rpc.mark;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an interface as a remote service whose calls are dispatched through a
 * {@link org.tenonframework.rpc.transport.RpcTransport}.
 *
 * <p>Interfaces annotated with {@code @Remote} can be injected directly into Tenon components;
 * {@code RpcModule} creates a JDK dynamic proxy for each field. The service name defaults to
 * the interface's canonical name when {@link #value()} is empty.</p>
 *
 * <pre>
 * &#64;Remote("example.Greeter")
 * public interface Greeter {
 *     String sayHello(String name);
 * }
 * </pre>
 *
 * @author Tang
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Remote {

    /**
     * Returns the remote service name, or an empty string to use the interface canonical name.
     * @return the service name
     */
    String value() default "";

    /**
     * Returns the optional service group used by transports that support grouping.
     * @return the group
     */
    String group() default "";

    /**
     * Returns the optional service version used by transports that support versioning.
     * @return the version
     */
    String version() default "";
}
