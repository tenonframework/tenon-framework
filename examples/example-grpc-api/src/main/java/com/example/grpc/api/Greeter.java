package com.example.grpc.api;

import org.tenonframework.rpc.mark.Remote;

import java.util.Map;

/**
 * Shared remote contract published by the {@code example-grpc-api} module and used by both
 * {@code example-grpc-server} and {@code example-grpc-client}.
 *
 * @author Tang
 */
@Remote("example.Greeter")
public interface Greeter {

    /**
     * Returns a greeting from the provider instance that handled the call.
     * @param name the caller name
     * @return the greeting text
     */
    String greet(String name);

    /**
     * Echoes the propagated {@code trace-id} value from {@code RpcContext}.
     * @return the trace id, or an empty string when none was propagated
     */
    String traceId();

    /**
     * Returns diagnostic information about the provider instance.
     * @return an immutable-style map of instance metadata
     */
    Map<String, String> serverInfo();
}
