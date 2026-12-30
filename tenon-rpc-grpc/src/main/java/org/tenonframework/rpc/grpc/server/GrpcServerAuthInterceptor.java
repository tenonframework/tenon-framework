package org.tenonframework.rpc.grpc.server;

import io.grpc.ServerInterceptor;

/**
 * Marker interface for user-contributed gRPC server authentication interceptors.
 *
 * <p>Bind an implementation as a Guice {@code @Bean} to supply custom authentication
 * (for example OAuth 2.0 or an internal identity protocol). A non-loopback gRPC server
 * accepts this interceptor as satisfying its authentication requirement, in addition to
 * {@code server-auth-token} and mutual TLS client certificates.</p>
 *
 * @author Tang
 */
public interface GrpcServerAuthInterceptor extends ServerInterceptor {
}
