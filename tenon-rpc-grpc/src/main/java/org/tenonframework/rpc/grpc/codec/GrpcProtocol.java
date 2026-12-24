package org.tenonframework.rpc.grpc.codec;

import io.grpc.MethodDescriptor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/**
 * Shared gRPC method descriptor for Tenon's generic JSON envelope protocol.
 *
 * <p>A single unary method {@code tenon.rpc.RpcService/Invoke} carries the service name,
 * method name, JSON-encoded arguments/result and propagated metadata. This avoids requiring
 * generated protobuf stubs for every {@code @Remote} interface while still running on standard
 * gRPC over Netty HTTP/2.</p>
 *
 * @author Tang
 */
public final class GrpcProtocol {

    /** Full method name of the generic invoke endpoint. */
    public static final String SERVICE_NAME = "tenon.rpc.RpcService";

    /** Method name of the generic invoke endpoint. */
    public static final String METHOD_NAME = "Invoke";

    /** Descriptor shared by the client transport and the embedded server. */
    public static final MethodDescriptor<byte[], byte[]> INVOKE =
            MethodDescriptor.<byte[], byte[]>newBuilder()
                    .setType(MethodDescriptor.MethodType.UNARY)
                    .setFullMethodName(MethodDescriptor.generateFullMethodName(SERVICE_NAME, METHOD_NAME))
                    .setRequestMarshaller(ByteArrayMarshaller.INSTANCE)
                    .setResponseMarshaller(ByteArrayMarshaller.INSTANCE)
                    .build();

    private GrpcProtocol() {
    }

    /**
     * Raw byte-array marshaller avoiding protobuf message generation.
     *
     * @author Tang
     */
    public static final class ByteArrayMarshaller implements MethodDescriptor.Marshaller<byte[]> {

        /** Shared instance. */
        public static final ByteArrayMarshaller INSTANCE = new ByteArrayMarshaller();

        private ByteArrayMarshaller() {
        }

        @Override
        public InputStream stream(byte[] value) {
            return new ByteArrayInputStream(value);
        }

        @Override
        public byte[] parse(InputStream stream) {
            try {
                return stream.readAllBytes();
            } catch (java.io.IOException e) {
                throw new RuntimeException("Failed to read gRPC envelope bytes", e);
            }
        }
    }
}
