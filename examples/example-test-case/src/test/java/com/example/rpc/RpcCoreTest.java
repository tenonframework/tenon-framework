package com.example.rpc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.rpc.client.RpcProxyFactory;
import org.tenonframework.rpc.config.RpcConfigLoader;
import org.tenonframework.rpc.config.RpcConfiguration;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.mark.RemoteMethod;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.message.RpcResponse;
import org.tenonframework.rpc.retry.RpcInvoker;
import org.tenonframework.rpc.transport.RpcTransport;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the transport-neutral tenon-rpc core: context propagation, proxy, timeout and retry.
 *
 * @author Tang
 */
class RpcCoreTest {

    @AfterEach
    void resetContext() {
        RpcContext.configure(RpcContext.DEFAULT_PREFIX, true);
        RpcContext.clear();
    }

    @Test
    void threadValuePropagationCrossesChildThreadsAndWrappedTasks() throws Exception {
        RpcContext.put("trace-id", "trace-1");
        assertEquals("trace-1", RpcContext.get("trace-id"));
        assertEquals("x-tenon-trace-id", RpcContext.wireKey("trace-id"));
        assertEquals("trace-id", RpcContext.logicalKey("x-tenon-trace-id"));
        assertNull(RpcContext.logicalKey("other-header"));

        AtomicReference<String> wrappedValue = new AtomicReference<>();
        AtomicReference<String> callableValue = new AtomicReference<>();
        RpcContext.callWith(Map.of("trace-id", "trace-2"), () -> {
            assertEquals("trace-2", RpcContext.get("trace-id"));
            Thread worker = new Thread(RpcContext.wrap(
                    () -> wrappedValue.set(RpcContext.get("trace-id"))));
            worker.start();
            worker.join();
            java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                callableValue.set(pool.submit(RpcContext.wrap(() -> RpcContext.get("trace-id"))).get());
            } finally {
                pool.shutdown();
            }
            return null;
        });
        assertEquals("trace-2", wrappedValue.get());
        assertEquals("trace-2", callableValue.get());
        assertEquals("trace-1", RpcContext.get("trace-id"), "Outer scope must be restored");

        RpcContext.remove("trace-id");
        assertNull(RpcContext.get("trace-id"));
    }

    @Test
    void configLoaderReadsKebabAndCamelKeysAndPropagationSettings() {
        RpcConfiguration config = RpcConfigLoader.from(Map.of(
                "enabled", "true",
                "timeout-millis", "4500",
                "retries", 3,
                "retry-delay-millis", "25",
                "retry-on", List.of("timeout", "UNAVAILABLE"),
                "propagation", Map.of("enabled", "false", "prefix", "x-demo-")));
        assertTrue(config.isEnabled());
        assertEquals(4500, config.getTimeoutMillis());
        assertEquals(3, config.getRetries());
        assertEquals(25, config.getRetryDelayMillis());
        assertTrue(config.getRetryOn().contains("timeout"));
        assertTrue(config.getRetryOn().contains("unavailable"));
        assertFalse(config.isPropagationEnabled());
        assertEquals("x-demo-", config.getPropagationPrefix());
    }

    @Test
    void proxyDispatchesResolvedRequestAndHonorsMethodOverrides() {
        AtomicReference<RpcRequest> captured = new AtomicReference<>();
        RpcTransport transport = request -> {
            captured.set(request);
            Object[] args = request.arguments();
            return RpcResponse.ok(args.length == 0 ? "pong" : "pong:" + args[0]);
        };
        RpcInvoker invoker = new RpcInvoker(new RpcConfiguration(), transport);
        try {
            EchoService service = RpcProxyFactory.create(EchoService.class, invoker);
            RpcContext.put("trace-id", "abc");
            assertEquals("pong:hi", service.echo("hi"));
            RpcRequest request = captured.get();
            assertEquals("example.EchoService", request.service());
            assertEquals("echo", request.method());
            assertEquals("x-tenon-trace-id", request.headers().keySet().iterator().next());
            assertEquals("abc", request.headers().values().iterator().next());

            assertEquals("pong", service.ping());
            assertEquals("Ping", captured.get().method());
            assertEquals(1500, captured.get().timeoutMillis());
            assertEquals(0, captured.get().retries());
            assertTrue(service.toString().contains("example.EchoService"));
            assertEquals("default", service.defaultReply());
        } finally {
            invoker.close();
        }
    }

    @Test
    void invokerRetriesRetryableFailuresAndStopsOnNonRetryable() {
        AtomicInteger attempts = new AtomicInteger();
        RpcTransport retryable = request -> {
            if (attempts.incrementAndGet() < 3) {
                return RpcResponse.failure(new RpcException("UNAVAILABLE", "transient", true));
            }
            return RpcResponse.ok("ok");
        };
        RpcConfiguration config = new RpcConfiguration();
        config.setRetries(3);
        config.setRetryDelayMillis(0);
        RpcInvoker invoker = new RpcInvoker(config, retryable);
        try {
            RpcRequest request = RpcRequest.builder().service("svc").method("call").build();
            assertEquals("ok", invoker.invoke(request).result());
            assertEquals(3, attempts.get());
        } finally {
            invoker.close();
        }

        AtomicInteger fatalAttempts = new AtomicInteger();
        RpcInvoker fatalInvoker = new RpcInvoker(config, request -> {
            fatalAttempts.incrementAndGet();
            return RpcResponse.failure(new RpcException("INVALID_ARGUMENT", "bad", false));
        });
        try {
            RpcRequest request = RpcRequest.builder().service("svc").method("call").build();
            RpcException error = assertThrows(RpcException.class, () -> fatalInvoker.invoke(request));
            assertEquals("INVALID_ARGUMENT", error.status());
            assertEquals(1, fatalAttempts.get());
        } finally {
            fatalInvoker.close();
        }
    }

    @Test
    void invokerEnforcesTimeoutWhenTransportHasNoNativeDeadline() {
        RpcConfiguration config = new RpcConfiguration();
        config.setRetries(0);
        RpcInvoker invoker = new RpcInvoker(config, request -> {
            Thread.sleep(3000);
            return RpcResponse.ok("late");
        });
        try {
            RpcRequest request = RpcRequest.builder()
                    .service("svc").method("slow").timeoutMillis(80).build();
            RpcException error = assertThrows(RpcException.class, () -> invoker.invoke(request));
            assertEquals("DEADLINE_EXCEEDED", error.status());
            assertTrue(error.retryable());
        } finally {
            invoker.close();
        }
    }

    @Test
    void proxyWrapsCheckedFailuresAndPropagatesRuntimeErrors() {
        RpcInvoker invoker = new RpcInvoker(new RpcConfiguration(),
                request -> RpcResponse.failure(new IllegalStateException("boom")));
        try {
            EchoService service = RpcProxyFactory.create(EchoService.class, invoker);
            assertEquals("boom", assertThrows(IllegalStateException.class,
                    () -> service.echo("x")).getMessage());
        } finally {
            invoker.close();
        }
    }

    @Remote("example.EchoService")
    public interface EchoService {

        String echo(String value);

        @RemoteMethod(name = "Ping", timeoutMillis = 1500, retries = 0)
        String ping();

        default String defaultReply() {
            return "default";
        }
    }

    @Remote
    public interface ReturnsList {

        List<String> values();
    }
}
