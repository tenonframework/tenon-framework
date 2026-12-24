package org.tenonframework.rpc.registry.etcd;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates the etcd registry when
 * {@code tenon-rpc-registry-etcd} is on the classpath.
 *
 * @author Tang
 */
public final class EtcdModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the etcd registry module
     */
    @Override
    public Module getModule() {
        return new EtcdModule();
    }

    /**
     * Returns the provider order, after {@code tenon-rpc-grpc}.
     * @return the order
     */
    @Override
    public int order() {
        return 40;
    }
}
