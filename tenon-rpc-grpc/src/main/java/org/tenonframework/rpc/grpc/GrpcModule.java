package org.tenonframework.rpc.grpc;

import com.google.inject.AbstractModule;
import com.google.inject.Scopes;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.config.GrpcConfigLoader;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.server.GrpcServerLifecycle;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;
import org.tenonframework.rpc.transport.RpcTransport;

/**
 * Guice module that binds the gRPC transport and embedded server lifecycle.
 *
 * @author Tang
 */
public final class GrpcModule extends AbstractModule {

    /**
     * Creates a new GrpcModule.
     */
    public GrpcModule() {
    }

    @Override
    protected void configure() {
        bind(GrpcConfiguration.class).toInstance(GrpcConfigLoader.load());
        bind(GrpcCodec.class).in(Scopes.SINGLETON);
        bind(GrpcTransport.class).in(Scopes.SINGLETON);
        bind(RpcTransport.class).to(GrpcTransport.class);
        bind(GrpcServerLifecycle.class).in(Scopes.SINGLETON);
    }
}
