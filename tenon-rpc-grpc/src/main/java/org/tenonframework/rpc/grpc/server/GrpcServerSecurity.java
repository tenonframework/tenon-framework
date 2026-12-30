package org.tenonframework.rpc.grpc.server;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.grpc.netty.GrpcSslContexts;
import io.netty.handler.ssl.ClientAuth;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;

import javax.net.ssl.SSLException;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Transport security and authentication helpers for the embedded gRPC server and client.
 *
 * <p>By default the server binds only to loopback. Binding to a non-loopback address requires
 * both TLS encryption and caller authentication so that {@code @RpcService} and protobuf
 * services cannot be invoked in plaintext by any reachable client.</p>
 *
 * @author Tang
 */
public final class GrpcServerSecurity {

    private static final String AUTHORIZATION_HEADER = "authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Metadata.Key<String> AUTHORIZATION_KEY =
            Metadata.Key.of(AUTHORIZATION_HEADER, Metadata.ASCII_STRING_MARSHALLER);

    private GrpcServerSecurity() {
    }

    /**
     * Returns whether the configured bind host is restricted to the local machine.
     * @param host the bind host
     * @return {@code true} for localhost, {@code ::1} or the {@code 127.0.0.0/8} range
     */
    public static boolean isLoopback(String host) {
        if (host == null) {
            return false;
        }
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        return "localhost".equals(normalized)
                || "::1".equals(normalized)
                || "[::1]".equals(normalized)
                || "127.0.0.1".equals(normalized)
                || normalized.startsWith("127.");
    }

    /**
     * Rejects non-loopback server bindings that lack TLS or caller authentication.
     * @param config the gRPC configuration
     * @param customAuthInterceptor whether a {@link GrpcServerAuthInterceptor} bean is present
     * @throws IllegalStateException when the host is remotely reachable without TLS and auth
     */
    public static void validateServerSecurity(GrpcConfiguration config, boolean customAuthInterceptor) {
        if (isLoopback(config.getServerHost())) {
            return;
        }
        if (!config.hasServerTls()) {
            throw new IllegalStateException("gRPC server host '" + config.getServerHost()
                    + "' is not loopback: server-cert-chain-file and server-private-key-file"
                    + " are required before binding to a remotely reachable address");
        }
        boolean authenticated = config.hasServerAuthToken()
                || config.hasServerClientCertVerification()
                || customAuthInterceptor;
        if (!authenticated) {
            throw new IllegalStateException("gRPC server host '" + config.getServerHost()
                    + "' is not loopback: server-auth-token, server-trust-cert-collection-file"
                    + " (mTLS) or a GrpcServerAuthInterceptor bean is required");
        }
    }

    /**
     * Builds the server SSL context from the configured PEM files.
     * @param config the gRPC configuration
     * @return the SSL context
     * @throws SSLException when the certificates cannot be loaded
     */
    public static SslContext serverSslContext(GrpcConfiguration config) throws SSLException {
        SslContextBuilder builder = GrpcSslContexts.forServer(
                new File(config.getServerCertChainFile()),
                new File(config.getServerPrivateKeyFile()));
        if (config.hasServerClientCertVerification()) {
            builder.trustManager(new File(config.getServerTrustCertCollectionFile()))
                    .clientAuth(ClientAuth.REQUIRE);
        }
        return builder.build();
    }

    /**
     * Builds the client SSL context from the configured PEM files, falling back to the JDK
     * trust store when no custom trust collection is configured.
     * @param config the gRPC configuration
     * @return the SSL context
     * @throws SSLException when the certificates cannot be loaded
     */
    public static SslContext clientSslContext(GrpcConfiguration config) throws SSLException {
        SslContextBuilder builder = GrpcSslContexts.forClient();
        if (!config.getClientTrustCertCollectionFile().isEmpty()) {
            builder.trustManager(new File(config.getClientTrustCertCollectionFile()));
        }
        if (config.hasClientTls()) {
            builder.keyManager(new File(config.getClientCertChainFile()),
                    new File(config.getClientPrivateKeyFile()));
        }
        return builder.build();
    }

    /**
     * Returns a server interceptor that requires a constant-time matching bearer token.
     * @param expectedToken the configured token
     * @return the interceptor
     */
    public static ServerInterceptor tokenInterceptor(String expectedToken) {
        byte[] expected = (BEARER_PREFIX + expectedToken).getBytes(StandardCharsets.UTF_8);
        return new ServerInterceptor() {
            @Override
            public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
                    ServerCall<ReqT, RespT> call, Metadata headers,
                    ServerCallHandler<ReqT, RespT> next) {
                String provided = headers.get(AUTHORIZATION_KEY);
                if (provided == null || !MessageDigest.isEqual(
                        expected, provided.getBytes(StandardCharsets.UTF_8))) {
                    call.close(Status.UNAUTHENTICATED.withDescription("Authentication required"),
                            new Metadata());
                    return new ServerCall.Listener<ReqT>() {
                    };
                }
                return next.startCall(call, headers);
            }
        };
    }

    /**
     * Returns the header value carrying the configured bearer token for client calls.
     * @param config the gRPC configuration
     * @return the value, or {@code null} when token authentication is not configured
     */
    public static String clientAuthorization(GrpcConfiguration config) {
        return config.hasServerAuthToken() ? BEARER_PREFIX + config.getServerAuthToken() : null;
    }

    /**
     * Returns the gRPC metadata key used for bearer authentication.
     * @return the metadata key
     */
    public static Metadata.Key<String> authorizationKey() {
        return AUTHORIZATION_KEY;
    }
}
