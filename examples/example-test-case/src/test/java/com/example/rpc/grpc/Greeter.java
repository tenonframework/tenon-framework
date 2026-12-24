package com.example.rpc.grpc;

import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.mark.RemoteMethod;

/**
 * Remote greeter contract used by the gRPC integration tests.
 *
 * @author Tang
 */
@Remote("example.Greeter")
public interface Greeter {

    /**
     * Greets a person described by a POJO.
     * @param request the request
     * @return the greeting
     */
    String greet(GreetingRequest request);

    /**
     * Sends a one-way notification (void result).
     * @param message the message
     */
    void notifyMessage(String message);

    /**
     * Returns the propagated trace id visible on the server thread.
     * @return the trace id
     */
    String traceId();

    /**
     * Always fails with a non-retryable error.
     * @param reason the reason
     * @return never returns normally
     */
    String fail(String reason);

    /**
     * Fails transiently twice before succeeding.
     * @return the result
     */
    String flaky();

    /**
     * Sleeps to trigger a client deadline.
     * @return never returns normally within the short deadline
     */
    String slow();

    /**
     * Uses a gRPC-style capitalized method name override.
     * @return the pong text
     */
    @RemoteMethod(name = "Ping", timeoutMillis = 2000, retries = 0)
    String ping();

    /**
     * Returns a POJO result.
     * @param name the name
     * @return the greeting response
     */
    GreetingRequest echoPojo(String name);
}
