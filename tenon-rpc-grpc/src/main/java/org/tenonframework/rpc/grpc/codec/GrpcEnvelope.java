package org.tenonframework.rpc.grpc.codec;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wire envelope carrying one RPC invocation or its response over gRPC.
 *
 * <p>Arguments and results are embedded as native JSON nodes ({@code args} / {@code result}) so
 * a call requires only one serialization pass without double-escaping. The legacy string fields
 * {@code argsJson} / {@code resultJson} are still accepted on deserialization and emitted when an
 * envelope was constructed with the legacy setters, keeping wire compatibility with older peers.</p>
 *
 * @author Tang
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class GrpcEnvelope {

    private String service;
    private String method;

    @JsonProperty("args")
    private JsonNode args;

    @JsonProperty("argsJson")
    private String legacyArgsJson;

    @JsonProperty("result")
    private JsonNode result;

    @JsonProperty("resultJson")
    private String legacyResultJson;

    private String errorCode;
    private String errorMessage;
    private boolean retryable;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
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
     * Returns the native JSON arguments node.
     * @return the arguments node, or {@code null}
     */
    public JsonNode getArgs() {
        return args;
    }

    /**
     * Sets the native JSON arguments node.
     * @param args the arguments node
     */
    public void setArgs(JsonNode args) {
        this.args = args;
        if (args != null) {
            this.legacyArgsJson = null;
        }
    }

    /**
     * Returns the JSON array of call arguments in legacy string form.
     * @return the arguments JSON, or {@code null}
     */
    @JsonIgnore
    public String getArgsJson() {
        return args != null ? args.toString() : legacyArgsJson;
    }

    /**
     * Sets the JSON array of call arguments in legacy string form.
     * @param argsJson the arguments JSON
     */
    @JsonIgnore
    public void setArgsJson(String argsJson) {
        this.legacyArgsJson = argsJson;
        if (argsJson != null) {
            this.args = null;
        }
    }

    /**
     * Returns the native JSON result node.
     * @return the result node, or {@code null}
     */
    public JsonNode getResult() {
        return result;
    }

    /**
     * Sets the native JSON result node.
     * @param result the result node
     */
    public void setResult(JsonNode result) {
        this.result = result;
        if (result != null) {
            this.legacyResultJson = null;
        }
    }

    /**
     * Returns the JSON-encoded result value in legacy string form.
     * @return the result JSON, or {@code null}
     */
    @JsonIgnore
    public String getResultJson() {
        return result != null ? result.toString() : legacyResultJson;
    }

    /**
     * Sets the JSON-encoded result value in legacy string form.
     * @param resultJson the result JSON
     */
    @JsonIgnore
    public void setResultJson(String resultJson) {
        this.legacyResultJson = resultJson;
        if (resultJson != null) {
            this.result = null;
        }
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
