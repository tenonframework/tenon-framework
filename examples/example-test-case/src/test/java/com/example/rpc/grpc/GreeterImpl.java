package com.example.rpc.grpc;

import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.grpc.mark.RpcService;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Server-side implementation of {@link Greeter}.
 *
 * @author Tang
 */
@RpcService
public final class GreeterImpl implements Greeter {

    private final AtomicReference<String> lastNotification = new AtomicReference<>();
    private final AtomicInteger flakyCalls = new AtomicInteger();

    /**
     * Returns the last notification received by this instance.
     * @return the message
     */
    public String lastNotification() {
        return lastNotification.get();
    }

    /**
     * Returns how many times the flaky method has been called.
     * @return the call count
     */
    public int flakyCalls() {
        return flakyCalls.get();
    }

    @Override
    public String greet(GreetingRequest request) {
        return "Hello " + request.name() + " (" + request.age() + ")";
    }

    @Override
    public void notifyMessage(String message) {
        lastNotification.set(message);
    }

    @Override
    public String traceId() {
        return RpcContext.get("trace-id");
    }

    @Override
    public String fail(String reason) {
        throw new RpcException("INVALID_ARGUMENT", "rejected: " + reason, false);
    }

    @Override
    public String flaky() {
        if (flakyCalls.incrementAndGet() < 3) {
            throw new RpcException("UNAVAILABLE", "transient failure", true);
        }
        return "recovered";
    }

    @Override
    public String slow() {
        try {
            Thread.sleep(400);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return "too-late";
    }

    @Override
    public String ping() {
        return "pong";
    }

    @Override
    public GreetingRequest echoPojo(String name) {
        return new GreetingRequest(name, 42);
    }
}
