package com.example.rpc.grpc;

import com.example.proto.api.GreeterGrpc;
import com.example.proto.api.HelloReply;
import com.example.proto.api.HelloRequest;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Scopes;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.rpc.RpcModule;
import org.tenonframework.rpc.client.RpcClientRegistry;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.server.GrpcServerLifecycle;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;
import org.tenonframework.rpc.transport.RpcTransport;

import java.net.ServerSocket;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests for protobuf-generated gRPC services sharing the embedded Tenon server.
 *
 * @author Tang
 */
class GrpcProtoIntegrationTest {

    private Injector injector;
    private GrpcServerLifecycle lifecycle;
    private GrpcTransport transport;

    @BeforeEach
    void startServer() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        GrpcConfiguration grpcConfig = new GrpcConfiguration();
        grpcConfig.setEnabled(true);
        grpcConfig.setServerEnabled(true);
        grpcConfig.setServerHost("127.0.0.1");
        grpcConfig.setServerPort(port);
        grpcConfig.setClientTarget("127.0.0.1:" + port);
        grpcConfig.setShutdownTimeoutSeconds(2);
        RpcContext.configure(RpcContext.DEFAULT_PREFIX, true);

        injector = Guice.createInjector(new RpcModule(), new AbstractModule() {
            @Override
            protected void configure() {
                bind(GrpcConfiguration.class).toInstance(grpcConfig);
                bind(GrpcCodec.class).in(Scopes.SINGLETON);
                bind(GrpcTransport.class).in(Scopes.SINGLETON);
                bind(RpcTransport.class).to(GrpcTransport.class);
                bind(GrpcServerLifecycle.class).in(Scopes.SINGLETON);
                bind(GreeterImpl.class).in(Scopes.SINGLETON);
                bind(ProtoGreeterService.class).in(Scopes.SINGLETON);
            }
        });
        lifecycle = injector.getInstance(GrpcServerLifecycle.class);
        lifecycle.onApplicationEvent(new ContextRefreshedEvent(injector));
        transport = injector.getInstance(GrpcTransport.class);
    }

    @AfterEach
    void stopServer() {
        if (transport != null) {
            transport.close();
        }
        if (lifecycle != null) {
            lifecycle.shutdown();
        }
        RpcContext.clear();
    }

    @Test
    void envelopeAndProtoServicesShareOneServer() {
        assertTrue(lifecycle.services().contains("example.Greeter"));
        assertTrue(lifecycle.protoServices().contains("example.proto.Greeter"));
        assertTrue(lifecycle.port() > 0);
        Greeter greeter = injector.getInstance(RpcClientRegistry.class).get(Greeter.class);
        assertEquals("Hello Tenon (25)", greeter.greet(new GreetingRequest("Tenon", 25)));
    }

    @Test
    void protoStubPropagatesThreadValueMetadataAndRestoresCallerScope() throws Exception {
        GreeterGrpc.GreeterBlockingStub stub = transport
                .stub("example.proto.Greeter", GreeterGrpc::newBlockingStub)
                .withDeadlineAfter(3, TimeUnit.SECONDS);
        HelloReply reply = RpcContext.callWith(
                Collections.singletonMap("trace-id", "proto-trace-42"),
                () -> stub.sayHello(HelloRequest.newBuilder().setName("Tenon").build()));
        assertEquals("Hello Tenon from proto", reply.getMessage());
        assertEquals("proto-trace-42", reply.getTraceId());
        assertNull(RpcContext.get("trace-id"));
    }

    @Test
    void protoStubHonorsDeadline() {
        GreeterGrpc.GreeterBlockingStub stub = transport
                .stub("example.proto.Greeter", GreeterGrpc::newBlockingStub)
                .withDeadlineAfter(100, TimeUnit.MILLISECONDS);
        StatusRuntimeException failure = assertThrows(StatusRuntimeException.class,
                () -> stub.sayHello(HelloRequest.newBuilder().setName("slow").build()));
        assertEquals(Status.Code.DEADLINE_EXCEEDED, failure.getStatus().getCode());
    }

    /**
     * Protobuf service implementation registered directly as a Guice binding.
     *
     * @author Tang
     */
    public static final class ProtoGreeterService extends GreeterGrpc.GreeterImplBase {

        @Override
        public void sayHello(HelloRequest request, StreamObserver<HelloReply> responseObserver) {
            if ("slow".equals(request.getName())) {
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            String traceId = RpcContext.get("trace-id");
            HelloReply reply = HelloReply.newBuilder()
                    .setMessage("Hello " + request.getName() + " from proto")
                    .setTraceId(traceId == null ? "" : traceId)
                    .setInstance("proto-test")
                    .build();
            responseObserver.onNext(reply);
            responseObserver.onCompleted();
        }
    }
}
