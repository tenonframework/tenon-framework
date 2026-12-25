package org.tenonframework.rpc.grpc.codec;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.tenonframework.rpc.message.RpcRequest;

/**
 * Jackson-based serializer for the gRPC JSON envelope and RPC arguments/results.
 *
 * <p>Arguments and results are embedded as native JSON nodes to avoid double JSON escaping and
 * redundant serialization passes. Legacy envelopes carrying string {@code argsJson} /
 * {@code resultJson} fields are decoded transparently.</p>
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
        envelope.setArgs(toJsonNode(request.arguments()));
        return encodeEnvelope(envelope);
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
     * Decodes envelope bytes, normalizing legacy string payloads into JSON nodes.
     * @param bytes the serialized bytes
     * @return the envelope
     */
    public GrpcEnvelope decodeEnvelope(byte[] bytes) {
        try {
            GrpcEnvelope envelope = mapper.readValue(bytes, GrpcEnvelope.class);
            if (envelope.getArgs() == null && envelope.getArgsJson() != null) {
                envelope.setArgs(mapper.readTree(envelope.getArgsJson()));
            }
            if (envelope.getResult() == null && envelope.getResultJson() != null) {
                envelope.setResult(mapper.readTree(envelope.getResultJson()));
            }
            return envelope;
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
            return decodeArguments(mapper.readTree(argsJson), parameterTypes);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC arguments: " + argsJson, e);
        }
    }

    /**
     * Deserializes a decoded JSON arguments node into typed Java arguments.
     * @param array the arguments node
     * @param parameterTypes the target parameter types
     * @return the typed arguments
     */
    public Object[] decodeArguments(JsonNode array, Class<?>[] parameterTypes) {
        if (parameterTypes == null || parameterTypes.length == 0) {
            return new Object[0];
        }
        if (array == null || array.isNull()) {
            return new Object[parameterTypes.length];
        }
        try {
            Object[] arguments = new Object[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                JsonNode node = array.isArray() && i < array.size() ? array.get(i) : null;
                arguments[i] = node == null || node.isNull()
                        ? null : mapper.treeToValue(node, parameterTypes[i]);
            }
            return arguments;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC arguments: " + array, e);
        }
    }

    /**
     * Serializes a result value into a JSON node for embedding in the envelope.
     * @param result the result
     * @return the JSON node, or {@code null} for a {@code void} result
     */
    public JsonNode toJsonNode(Object result) {
        return result == null ? null : mapper.valueToTree(result);
    }

    /**
     * Serializes a result value to JSON.
     * @param result the result
     * @return the JSON string, or {@code null} for a {@code void} result
     */
    public String encodeResult(Object result) {
        JsonNode node = toJsonNode(result);
        return node == null ? null : node.toString();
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
            return decodeResult(mapper.readTree(resultJson), returnType);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC result as "
                    + returnType.getName() + ": " + resultJson, e);
        }
    }

    /**
     * Deserializes a decoded JSON result node to the declared return type.
     * @param resultNode the result node
     * @param returnType the declared return type
     * @return the typed result
     */
    public Object decodeResult(JsonNode resultNode, Class<?> returnType) {
        if (returnType == void.class || returnType == Void.class
                || resultNode == null || resultNode.isNull()) {
            return null;
        }
        try {
            return mapper.treeToValue(resultNode, mapper.constructType(returnType));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decode RPC result as "
                    + returnType.getName() + ": " + resultNode, e);
        }
    }
}
