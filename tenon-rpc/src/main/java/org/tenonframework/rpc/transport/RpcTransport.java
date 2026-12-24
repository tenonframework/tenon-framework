package org.tenonframework.rpc.transport;

import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.message.RpcResponse;

/**
 * Transport contract for remote procedure calls. Implementations marshal an
 * {@link RpcRequest} to a specific wire protocol and return an {@link RpcResponse}.
 *
 * @author Tang
 */
public interface RpcTransport {

    /**
     * Sends one invocation and returns its response.
     * @param request the resolved request
     * @return the response, never {@code null}
     * @throws Exception when the transport fails
     */
    RpcResponse invoke(RpcRequest request) throws Exception;

    /**
     * Returns whether this transport enforces {@link RpcRequest#timeoutMillis()} itself.
     * When {@code false}, {@code RpcInvoker} applies the deadline around the call.
     * @return {@code true} when the transport handles deadlines natively
     */
    default boolean supportsTimeout() {
        return false;
    }

    /**
     * Returns a human-readable transport name used in logs and diagnostics.
     * @return the transport name
     */
    default String name() {
        return getClass().getSimpleName();
    }
}
