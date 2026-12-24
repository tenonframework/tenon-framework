package org.tenonframework.rpc.grpc.codec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wire envelope carrying one RPC invocation or its response over gRPC.
 *
 * @author Tang
 */
public final class GrpcEnvelope {

    private String service;
    private String method;
    private String argsJson;
    private String resultJson;
    private String errorCode;
    private String errorMessage;
    private boolean retryable;
    private Map<String, String> headers = new LinkedHashMap<>();

    /**
     * Creates an empty envelope for Jackson deserialization.
     */
    public GrpcEnvelope() {
    }

    /**
     * Returns the remote service name.
     * @return the service name
     */
    public String getService() {
        return service;
    }

    /**
     * Sets the remote service name.
     * @param service the service name
     */
    public void setService(String service) {
        this.service = service;
    }

    /**
     * Returns the remote method name.
     * @return the method name
     */
    public String getMethod() {
        return method;
    }

    /**
     * Sets the remote method name.
     * @param method the method name
     */
    public void setMethod(String method) {
        this.method = method;
    }

    /**
     * Returns the JSON array of call arguments.
     * @return the arguments JSON
     */
    public String getArgsJson() {
        return argsJson;
    }

    /**
     * Sets the JSON array of call arguments.
     * @param argsJson the arguments JSON
     */
    public void setArgsJson(String argsJson) {
        this.argsJson = argsJson;
    }

    /**
     * Returns the JSON-encoded result value.
     * @return the result JSON
     */
    public String getResultJson() {
        return resultJson;
    }

    /**
     * Sets the JSON-encoded result value.
     * @param resultJson the result JSON
     */
    public void setResultJson(String resultJson) {
        this.resultJson = resultJson;
    }

    /**
     * Returns the error status code, or {@code null} on success.
     * @return the error code
     */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * Sets the error status code.
     * @param errorCode the error code
     */
    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    /**
     * Returns the error message.
     * @return the error message
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * Sets the error message.
     * @param errorMessage the error message
     */
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    /**
     * Returns whether the error is retryable.
     * @return {@code true} when retryable
     */
    public boolean isRetryable() {
        return retryable;
    }

    /**
     * Sets whether the error is retryable.
     * @param retryable the flag
     */
    public void setRetryable(boolean retryable) {
        this.retryable = retryable;
    }

    /**
     * Returns the propagated wire metadata.
     * @return the headers
     */
    public Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * Sets the propagated wire metadata.
     * @param headers the headers
     */
    public void setHeaders(Map<String, String> headers) {
        this.headers = headers == null ? new LinkedHashMap<>() : new LinkedHashMap<>(headers);
    }
}
