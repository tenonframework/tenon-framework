package com.example.rpc.grpc;

import org.junit.jupiter.api.Test;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.codec.GrpcEnvelope;
import org.tenonframework.rpc.grpc.config.GrpcConfigLoader;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.message.RpcRequest;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies single-pass JSON envelopes, legacy wire compatibility and performance settings.
 *
 * @author Tang
 */
class GrpcCodecTest {

    private final GrpcCodec codec = new GrpcCodec();

    @Test
    void nativeEnvelopeEmbedsArgumentsWithoutDoubleEscaping() {
        RpcRequest request = RpcRequest.builder()
                .service("demo.Svc").method("echo")
                .arguments(new Object[]{"hello \"world\"", 7})
                .returnType(String.class).build();
        byte[] bytes = codec.encodeRequest(request);
        String json = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"args\":[\"hello \\\"world\\\"\",7]"), json);
        assertFalse(json.contains("\"argsJson\""), json);

        GrpcEnvelope decoded = codec.decodeEnvelope(bytes);
        assertArrayEquals(new Object[]{"hello \"world\"", 7},
                codec.decodeArguments(decoded.getArgs(), new Class<?>[]{String.class, int.class}));
    }

    @Test
    void legacyStringEnvelopesAreDecodedTransparently() {
        String legacyRequest = "{\"service\":\"demo.Svc\",\"method\":\"echo\","
                + "\"argsJson\":\"[\\\"legacy\\\",9]\",\"headers\":{}}";
        GrpcEnvelope request = codec.decodeEnvelope(
                legacyRequest.getBytes(StandardCharsets.UTF_8));
        assertArrayEquals(new Object[]{"legacy", 9},
                codec.decodeArguments(request.getArgs(), new Class<?>[]{String.class, int.class}));

        String legacyResponse = "{\"service\":\"demo.Svc\",\"method\":\"echo\","
                + "\"resultJson\":\"\\\"ok\\\"\"}";
        GrpcEnvelope response = codec.decodeEnvelope(
                legacyResponse.getBytes(StandardCharsets.UTF_8));
        assertEquals("ok", codec.decodeResult(response.getResult(), String.class));
    }

    @Test
    void legacySettersStillEmitLegacyFields() {
        GrpcEnvelope envelope = new GrpcEnvelope();
        envelope.setService("demo.Svc");
        envelope.setMethod("echo");
        envelope.setArgsJson("[\"legacy\"]");
        envelope.setResultJson("\"ok\"");
        String json = new String(codec.encodeEnvelope(envelope), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"argsJson\":\"[\\\"legacy\\\"]\""), json);
        assertTrue(json.contains("\"resultJson\":\"\\\"ok\\\"\""), json);
    }

    @Test
    void configLoaderReadsExecutorAndCompressionSettings() {
        Map<String, Object> grpc = new LinkedHashMap<>();
        grpc.put("server-executor", "fixed");
        grpc.put("server-executor-threads", 12);
        grpc.put("compression", "gzip");
        GrpcConfiguration config = GrpcConfigLoader.from(
                Collections.singletonMap("grpc", grpc));
        assertEquals("fixed", config.getServerExecutor());
        assertEquals(12, config.getServerExecutorThreads());
        assertEquals("gzip", config.getCompression());
        assertTrue(config.isGzipEnabled());
    }
}
