package org.tenonframework.rpc.grpc;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates gRPC support when {@code tenon-rpc-grpc} is on the
 * classpath.
 *
 * @author Tang
 */
public final class GrpcModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the gRPC module
     */
    @Override
    public Module getModule() {
        return new GrpcModule();
    }

    /**
     * Returns the provider order, after {@code tenon-rpc}.
     * @return the order
     */
    @Override
    public int order() {
        return 30;
    }
}
