package com.example.proto.client;

import com.example.proto.api.GreeterGrpc;
import com.example.proto.api.HelloReply;
import com.example.proto.api.HelloRequest;
import com.google.inject.Inject;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.grpc.transport.GrpcTransport;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Service bean calling the protobuf {@code example.proto.Greeter} service through a generated
 * blocking stub bound to {@link GrpcTransport}.
 *
 * <p>The {@code trace-id} value is written into {@link RpcContext}, attached as gRPC metadata by
 * the transport interceptor, and echoed by the provider. Provider instances are discovered from
 * etcd and selected round-robin.</p>
 *
 * @author Tang
 */
@Component
public final class ProtoGreeterConsumer {

    /** Fully qualified protobuf service name used for etcd registration and discovery. */
    public static final String SERVICE_NAME = GreeterGrpc.getServiceDescriptor().getName();

    private final GrpcTransport transport;

    /**
     * Creates the consumer with the gRPC transport.
     * @param transport the transport providing service discovery and context propagation
     */
    @Inject
    public ProtoGreeterConsumer(GrpcTransport transport) {
        this.transport = transport;
    }

    /**
     * Calls the remote protobuf service with the supplied trace id.
     *
     * @param name the caller name passed to the remote provider
     * @param traceId the trace id propagated through gRPC metadata
     * @return a map containing the reply, echoed trace id and provider instance
     */
    public Map<String, Object> greet(String name, String traceId) {
        try {
            return RpcContext.callWith(Collections.singletonMap("trace-id", traceId), () -> {
                GreeterGrpc.GreeterBlockingStub stub = transport
                        .stub(SERVICE_NAME, GreeterGrpc::newBlockingStub)
                        .withDeadlineAfter(3, TimeUnit.SECONDS);
                HelloReply reply = stub.sayHello(HelloRequest.newBuilder().setName(name).build());
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("reply", reply.getMessage());
                result.put("traceId", reply.getTraceId());
                result.put("server", reply.getInstance());
                return result;
            });
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Proto Greeter call failed", e);
        }
    }
}
