package org.tenonframework.rpc.grpc.server;

import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.tenonframework.rpc.grpc.codec.GrpcProtocol;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for gRPC server bind-address and authentication security.
 *
 * @author Tang
 */
class GrpcServerSecurityTest {

    @Test
    void defaultsToLoopbackAndDetectsLoopbackAddresses() {
        GrpcConfiguration config = new GrpcConfiguration();
        assertEquals("127.0.0.1", config.getServerHost());
        assertTrue(GrpcServerSecurity.isLoopback("127.0.0.1"));
        assertTrue(GrpcServerSecurity.isLoopback("localhost"));
        assertTrue(GrpcServerSecurity.isLoopback("::1"));
        assertFalse(GrpcServerSecurity.isLoopback("0.0.0.0"));
        assertFalse(GrpcServerSecurity.isLoopback("10.0.0.5"));
        GrpcServerSecurity.validateServerSecurity(config, false);
    }

    @Test
    void requiresBothTlsAndAuthenticationForNonLoopbackBinding() {
        GrpcConfiguration config = new GrpcConfiguration();
        config.setServerHost("0.0.0.0");
        assertThrows(IllegalStateException.class,
                () -> GrpcServerSecurity.validateServerSecurity(config, false));

        config.setServerCertChainFile("server.crt");
        config.setServerPrivateKeyFile("server.key");
        assertThrows(IllegalStateException.class,
                () -> GrpcServerSecurity.validateServerSecurity(config, false));

        config.setServerAuthToken("s3cr3t");
        GrpcServerSecurity.validateServerSecurity(config, false);

        GrpcConfiguration mtls = new GrpcConfiguration();
        mtls.setServerHost("0.0.0.0");
        mtls.setServerCertChainFile("server.crt");
        mtls.setServerPrivateKeyFile("server.key");
        mtls.setServerTrustCertCollectionFile("clients.crt");
        GrpcServerSecurity.validateServerSecurity(mtls, false);

        GrpcConfiguration custom = new GrpcConfiguration();
        custom.setServerHost("0.0.0.0");
        custom.setServerCertChainFile("server.crt");
        custom.setServerPrivateKeyFile("server.key");
        GrpcServerSecurity.validateServerSecurity(custom, true);
    }

    @Test
    void tokenInterceptorRejectsMissingAndInvalidTokens() {
        ServerInterceptor interceptor = GrpcServerSecurity.tokenInterceptor("s3cr3t");
        CapturingCall call = new CapturingCall();
        AtomicBoolean invoked = new AtomicBoolean();

        ServerCall.Listener<byte[]> listener = interceptor.interceptCall(
                call, new Metadata(), handler(invoked));
        assertNotNull(listener);
        assertFalse(invoked.get());
        assertEquals(Status.Code.UNAUTHENTICATED, call.closedStatus.getCode());

        CapturingCall invalidCall = new CapturingCall();
        Metadata invalid = new Metadata();
        invalid.put(GrpcServerSecurity.authorizationKey(), "Bearer wrong");
        interceptor.interceptCall(invalidCall, invalid, handler(invoked));
        assertFalse(invoked.get());
        assertEquals(Status.Code.UNAUTHENTICATED, invalidCall.closedStatus.getCode());
    }

    @Test
    void tokenInterceptorAcceptsMatchingToken() {
        ServerInterceptor interceptor = GrpcServerSecurity.tokenInterceptor("s3cr3t");
        CapturingCall call = new CapturingCall();
        Metadata headers = new Metadata();
        headers.put(GrpcServerSecurity.authorizationKey(), "Bearer s3cr3t");
        AtomicBoolean invoked = new AtomicBoolean();

        interceptor.interceptCall(call, headers, handler(invoked));
        assertTrue(invoked.get());
        assertNull(call.closedStatus);
    }

    private static ServerCallHandler<byte[], byte[]> handler(AtomicBoolean invoked) {
        return (call, headers) -> {
            invoked.set(true);
            return new ServerCall.Listener<byte[]>() {
            };
        };
    }

    private static final class CapturingCall extends ServerCall<byte[], byte[]> {
        private Status closedStatus;

        @Override
        public void request(int numMessages) {
        }

        @Override
        public void sendHeaders(Metadata headers) {
        }

        @Override
        public void sendMessage(byte[] message) {
        }

        @Override
        public void close(Status status, Metadata trailers) {
            this.closedStatus = status;
        }

        @Override
        public boolean isCancelled() {
            return false;
        }

        @Override
        public MethodDescriptor<byte[], byte[]> getMethodDescriptor() {
            return GrpcProtocol.INVOKE;
        }
    }
}
