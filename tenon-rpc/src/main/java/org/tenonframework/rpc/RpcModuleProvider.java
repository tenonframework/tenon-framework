package org.tenonframework.rpc;

import com.google.inject.Module;
import org.tenonframework.ioc.bind.TenonModuleProvider;

/**
 * ServiceLoader entry point that activates RPC support when {@code tenon-rpc} is on the classpath.
 *
 * @author Tang
 */
public final class RpcModuleProvider implements TenonModuleProvider {

    /**
     * Creates the contributed Guice module.
     * @return the RPC module
     */
    @Override
    public Module getModule() {
        return new RpcModule();
    }

    /**
     * Returns the provider order, before transport and web extensions.
     * @return the order
     */
    @Override
    public int order() {
        return 20;
    }
}
