package org.tenonframework.rpc.grpc.mark;

import org.tenonframework.ioc.mark.Component;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a Tenon component as an implementation of one or more {@link org.tenonframework.rpc.mark.Remote}
 * interfaces, exposed by the gRPC server on application startup.
 *
 * @author Tang
 */
@Documented
@Component
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RpcService {
}
