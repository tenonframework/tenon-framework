package org.tenonframework.rpc.message;

/**
 * Immutable result of an RPC invocation, holding either a value or a failure.
 *
 * @author Tang
 */
public final class RpcResponse {

    private final Object result;
    private final Throwable error;

    private RpcResponse(Object result, Throwable error) {
        this.result = result;
        this.error = error;
    }

    /**
     * Creates a successful response.
     * @param result the result, may be {@code null}
     * @return the response
     */
    public static RpcResponse ok(Object result) {
        return new RpcResponse(result, null);
    }

    /**
     * Creates a failed response.
     * @param error the failure
     * @return the response
     */
    public static RpcResponse failure(Throwable error) {
        if (error == null) {
            throw new IllegalArgumentException("error must not be null");
        }
        return new RpcResponse(null, error);
    }

    /**
     * Returns whether the invocation succeeded.
     * @return {@code true} on success
     */
    public boolean isSuccess() {
        return error == null;
    }

    /**
     * Returns the result value, or {@code null} on failure or for {@code void} methods.
     * @return the result
     */
    public Object result() {
        return result;
    }

    /**
     * Returns the failure, or {@code null} on success.
     * @return the error
     */
    public Throwable error() {
        return error;
    }
}
