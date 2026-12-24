package org.tenonframework.rpc.exception;

/**
 * Runtime exception raised when an RPC call fails, carrying a transport status and retry hint.
 *
 * @author Tang
 */
public class RpcException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String status;
    private final boolean retryable;

    /**
     * Creates an exception with an explicit status and retry hint.
     * @param status the status code
     * @param message the message
     * @param retryable whether the call may be retried
     */
    public RpcException(String status, String message, boolean retryable) {
        this(status, message, retryable, null);
    }

    /**
     * Creates a non-retryable exception with an explicit status and cause.
     * @param status the status code
     * @param message the message
     * @param cause the cause
     */
    public RpcException(String status, String message, Throwable cause) {
        this(status, message, false, cause);
    }

    /**
     * Creates an exception with an explicit status, retry hint and cause.
     * @param status the status code
     * @param message the message
     * @param retryable whether the call may be retried
     * @param cause the cause
     */
    public RpcException(String status, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.status = status == null ? "UNKNOWN" : status;
        this.retryable = retryable;
    }

    /**
     * Creates an exception with the default {@code UNKNOWN} status.
     * @param message the message
     * @param cause the cause
     */
    public RpcException(String message, Throwable cause) {
        this("UNKNOWN", message, false, cause);
    }

    /**
     * Returns the status code.
     * @return the status
     */
    public String status() {
        return status;
    }

    /**
     * Returns whether the transport considers this failure retryable.
     * @return {@code true} when retryable
     */
    public boolean retryable() {
        return retryable;
    }
}
