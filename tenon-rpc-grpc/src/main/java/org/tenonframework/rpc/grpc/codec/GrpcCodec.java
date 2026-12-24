package org.tenonframework.rpc.grpc.codec;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.tenonframework.rpc.message.RpcRequest;

import java.nio.charset.StandardCharsets;

/**
 * Jackson-based serializer for the gRPC JSON envelope and RPC arguments/results.
 *
 * @author Tang
 */
public final class GrpcCodec {

    private final ObjectMapper mapper;

    /**
     * Creates a codec with a configured Jackson mapper.
     */
    public GrpcCodec() {
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * Returns the underlying mapper.
     * @return the mapper
     */
    public ObjectMapper mapper() {
        return mapper;
    }

    /**
     * Encodes an RPC request into envelope bytes.
     * @param request the request
     * @return the serialized bytes
     */
    public byte[] encodeRequest(RpcRequest request) {
        GrpcEnvelope envelope = new GrpcEnvelope();
        envelope.setService(request.service());
        envelope.setMethod(request.method());
        envelope.setHeaders(request.headers());
        try {
            envelope.setArgsJson(mapper.writeValueAsString(request.arguments()));
            return mapper.writeValueAsBytes(envelope);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encode RPC request", e);
        }
    }

    /**
     * Encodes a response envelope into bytes.
     * @param envelope the envelope
     * @return the serialized bytes
     */
    public byte[] encodeEnvelope(GrpcEnvelope envelope) {
        try {
            return mapper.writeValueAsBytes(envelope);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encode RPC response", e);
        }
    }

    /**
     * Decodes envelope bytes.
     * @param bytes the serialized bytes
     * @return the envelope
     */
    public GrpcEnvelope decodeEnvelope(byte[] bytes) {
        try {
            return mapper.readValue(bytes, GrpcEnvelope.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC envelope", e);
        }
    }

    /**
     * Deserializes the JSON argument array into typed Java arguments.
     * @param argsJson the arguments JSON
     * @param parameterTypes the target parameter types
     * @return the typed arguments
     */
    public Object[] decodeArguments(String argsJson, Class<?>[] parameterTypes) {
        if (parameterTypes == null || parameterTypes.length == 0) {
            return new Object[0];
        }
        if (argsJson == null || argsJson.trim().isEmpty() || "null".equals(argsJson.trim())) {
            return new Object[parameterTypes.length];
        }
        try {
            JsonNode array = mapper.readTree(argsJson);
            Object[] arguments = new Object[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                JsonNode node = array.isArray() && i < array.size() ? array.get(i) : null;
                arguments[i] = node == null || node.isNull()
                        ? null : mapper.treeToValue(node, parameterTypes[i]);
            }
            return arguments;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC arguments: " + argsJson, e);
        }
    }

    /**
     * Serializes a result value to JSON.
     * @param result the result
     * @return the JSON string, or {@code null} for a {@code void} result
     */
    public String encodeResult(Object result) {
        if (result == null) {
            return null;
        }
        try {
            return mapper.writeValueAsString(result);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encode RPC result", e);
        }
    }

    /**
     * Deserializes a JSON result to the declared return type.
     * @param resultJson the result JSON
     * @param returnType the declared return type
     * @return the typed result
     */
    public Object decodeResult(String resultJson, Class<?> returnType) {
        if (returnType == void.class || returnType == Void.class
                || resultJson == null || resultJson.trim().isEmpty()
                || "null".equals(resultJson.trim())) {
            return null;
        }
        try {
            return mapper.readValue(resultJson.getBytes(StandardCharsets.UTF_8),
                    mapper.constructType(returnType));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC result as "
                    + returnType.getName() + ": " + resultJson, e);
        }
    }
}
