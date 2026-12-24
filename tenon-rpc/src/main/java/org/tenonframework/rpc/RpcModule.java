package org.tenonframework.rpc;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;
import com.google.inject.matcher.Matchers;
import org.tenonframework.rpc.client.RpcClientRegistry;
import org.tenonframework.rpc.client.RpcRemoteInjector;
import org.tenonframework.rpc.config.RpcConfiguration;
import org.tenonframework.rpc.config.RpcConfigLoader;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.retry.RpcInvoker;

/**
 * Guice module contributing the transport-neutral RPC infrastructure.
 *
 * <p>{@link RpcConfiguration} is bound from {@code config.yml}; {@link RpcInvoker} is bound as a
 * singleton so that transports providing it can share one timeout executor. Concrete transports
 * supply their own {@code RpcTransport} binding.</p>
 *
 * @author Tang
 */
public final class RpcModule extends AbstractModule {

    /**
     * Creates a new RpcModule.
     */
    public RpcModule() {
    }

    @Override
    protected void configure() {
        RpcConfiguration config = RpcConfigLoader.load();
        RpcContext.configure(config.getPropagationPrefix(), config.isPropagationEnabled());
        bind(RpcConfiguration.class).toInstance(config);
        bind(RpcInvoker.class).in(Scopes.SINGLETON);
        bind(RpcClientRegistry.class).in(Scopes.SINGLETON);
        bindListener(Matchers.any(), new RpcRemoteInjector(getProvider(RpcClientRegistry.class)));
    }
}
