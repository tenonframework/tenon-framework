package com.example.rpc.grpc;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Scopes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.rpc.RpcModule;
import org.tenonframework.rpc.client.RpcClientRegistry;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.mark.RpcService;
import org.tenonframework.rpc.grpc.server.GrpcServerLifecycle;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.transport.RpcTransport;

import java.net.ServerSocket;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the isolated business executor, MethodHandle dispatch and gzip compression over a
 * real gRPC Netty server.
 *
 * @author Tang
 */
class GrpcOptimizationIntegrationTest {

    private Injector injector;
    private GrpcServerLifecycle lifecycle;
    private GrpcTransport transport;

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
    void fixedExecutorKeepsSlowBusinessCallsOffEventLoop() throws Exception {
        start("fixed", 2, "none");
        OptimizedService service = injector.getInstance(RpcClientRegistry.class)
                .get(OptimizedService.class);
        String threadInfo = service.threadInfo();
        assertTrue(threadInfo.startsWith("fixed:tenon-rpc-grpc-"), threadInfo);

        CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> service.blocking(400));
        long started = System.nanoTime();
        try {
            assertEquals("fast", service.fast());
            long elapsedMs = (System.nanoTime() - started) / 1_000_000;
            assertTrue(elapsedMs < 300, "Fast call was delayed by slow call: " + elapsedMs + " ms");
        } finally {
            slow.join();
        }
    }

    @Test
    void virtualExecutorUsesVirtualThreadsWhenAvailable() throws Exception {
        start("virtual", 0, "none");
        OptimizedService service = injector.getInstance(RpcClientRegistry.class)
                .get(OptimizedService.class);
        String threadInfo = service.threadInfo();
        if (Runtime.version().feature() >= 21) {
            assertTrue(threadInfo.startsWith("virtual:"), threadInfo);
        } else {
            assertTrue(threadInfo.startsWith("fixed:tenon-rpc-grpc-"), threadInfo);
        }
    }

    @Test
    void gzipCompressionRoundTripsLargePayloads() throws Exception {
        start("fixed", 2, "gzip");
        OptimizedService service = injector.getInstance(RpcClientRegistry.class)
                .get(OptimizedService.class);
        StringBuilder payload = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            payload.append("tenon-grpc-gzip-");
        }
        String text = payload.toString();
        assertEquals(text, service.echo(text));
    }

    private void start(String executor, int threads, String compression) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        GrpcConfiguration config = new GrpcConfiguration();
        config.setEnabled(true);
        config.setServerEnabled(true);
        config.setServerHost("127.0.0.1");
        config.setServerPort(port);
        config.setClientTarget("127.0.0.1:" + port);
        config.setRegistryEnabled(false);
        config.setDiscoveryEnabled(false);
        config.setServerExecutor(executor);
        config.setServerExecutorThreads(threads);
        config.setCompression(compression);
        config.setShutdownTimeoutSeconds(2);

        RpcContext.configure(RpcContext.DEFAULT_PREFIX, true);
        injector = Guice.createInjector(new RpcModule(), new AbstractModule() {
            @Override
            protected void configure() {
                bind(GrpcConfiguration.class).toInstance(config);
                bind(GrpcCodec.class).in(Scopes.SINGLETON);
                bind(GrpcTransport.class).in(Scopes.SINGLETON);
                bind(RpcTransport.class).to(GrpcTransport.class);
                bind(GrpcServerLifecycle.class).in(Scopes.SINGLETON);
                bind(OptimizedServiceImpl.class).in(Scopes.SINGLETON);
            }
        });
        lifecycle = injector.getInstance(GrpcServerLifecycle.class);
        lifecycle.onApplicationEvent(new ContextRefreshedEvent(injector));
        transport = injector.getInstance(GrpcTransport.class);
    }

    /** Test contract for optimized gRPC calls. */
    @Remote("example.Optimized")
    public interface OptimizedService {

        /** Returns the executing thread mode and name. */
        String threadInfo();

        /** Returns immediately. */
        String fast();

        /** Sleeps for the given milliseconds before returning. */
        String blocking(long millis);

        /** Echoes the given payload. */
        String echo(String payload);
    }

    /** Test provider for optimized gRPC calls. */
    @RpcService
    public static final class OptimizedServiceImpl implements OptimizedService {

        @Override
        public String threadInfo() {
            boolean virtual = isVirtualThread();
            return (virtual ? "virtual:" : "fixed:")
                    + Thread.currentThread().getName();
        }

        @Override
        public String fast() {
            return "fast";
        }

        @Override
        public String blocking(long millis) {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "blocked";
        }

        @Override
        public String echo(String payload) {
            return payload;
        }

        private static boolean isVirtualThread() {
            try {
                return (Boolean) Thread.class.getMethod("isVirtual")
                        .invoke(Thread.currentThread());
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }
    }
}
