package com.example.rpc.grpc;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Scopes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.rpc.RpcModule;
import org.tenonframework.rpc.client.RpcClientRegistry;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.server.GrpcServerLifecycle;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.retry.RpcInvoker;
import org.tenonframework.rpc.transport.RpcTransport;

import java.net.ServerSocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests over a real gRPC Netty server and client channel.
 *
 * @author Tang
 */
class GrpcRpcIntegrationTest {

    private Injector injector;
    private GrpcServerLifecycle lifecycle;
    private GrpcTransport transport;
    private RpcInvoker invoker;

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
                bind(GreeterConsumer.class).in(Scopes.SINGLETON);
            }
        });
        lifecycle = injector.getInstance(GrpcServerLifecycle.class);
        lifecycle.onApplicationEvent(new ContextRefreshedEvent(injector));
        transport = injector.getInstance(GrpcTransport.class);
        invoker = injector.getInstance(RpcInvoker.class);
    }

    @AfterEach
    void stopServer() {
        if (invoker != null) {
            invoker.close();
        }
        if (transport != null) {
            transport.close();
        }
        if (lifecycle != null) {
            lifecycle.shutdown();
        }
        RpcContext.clear();
    }

    @Test
    void unaryCallPojoVoidResultAndAutomaticRemoteFieldInjection() {
        GreeterConsumer consumer = injector.getInstance(GreeterConsumer.class);
        Greeter greeter = consumer.greeter();
        assertNotNull(greeter);
        assertEquals("Hello Tenon (25)", greeter.greet(new GreetingRequest("Tenon", 25)));
        assertEquals(new GreetingRequest("Bob", 42), greeter.echoPojo("Bob"));
        greeter.notifyMessage("hello-async");
        assertEquals("hello-async", injector.getInstance(GreeterImpl.class).lastNotification());
        assertEquals("pong", greeter.ping());
        assertTrue(lifecycle.services().contains("example.Greeter"));
        assertTrue(lifecycle.port() > 0);
    }

    @Test
    void threadValueMetadataPropagatesToServerAndRestoresCallerScope() {
        Greeter greeter = injector.getInstance(RpcClientRegistry.class).get(Greeter.class);
        RpcContext.put("trace-id", "trace-over-grpc");
        assertEquals("trace-over-grpc", greeter.traceId());
        assertEquals("trace-over-grpc", RpcContext.get("trace-id"));
        RpcContext.clear();
        assertNull(greeter.traceId());
    }

    @Test
    void remoteErrorsRetryableFailuresAndDeadlinesAreMapped() {
        Greeter greeter = injector.getInstance(RpcClientRegistry.class).get(Greeter.class);
        RpcException error = assertThrows(RpcException.class, () -> greeter.fail("bad-input"));
        assertEquals("INVALID_ARGUMENT", error.status());
        assertTrue(error.getMessage().contains("rejected: bad-input"));

        assertEquals("recovered", greeter.flaky());
        assertEquals(3, injector.getInstance(GreeterImpl.class).flakyCalls());

        RpcRequest slow = RpcRequest.builder()
                .service("example.Greeter").method("slow")
                .returnType(String.class).timeoutMillis(100).retries(0).build();
        RpcException timeout = assertThrows(RpcException.class, () -> invoker.invoke(slow));
        assertEquals("DEADLINE_EXCEEDED", timeout.status());

        RpcRequest unknown = RpcRequest.builder()
                .service("example.Greeter").method("doesNotExist")
                .returnType(String.class).build();
        RpcException unimplemented = assertThrows(RpcException.class, () -> invoker.invoke(unknown));
        assertEquals("UNIMPLEMENTED", unimplemented.status());
    }
}
