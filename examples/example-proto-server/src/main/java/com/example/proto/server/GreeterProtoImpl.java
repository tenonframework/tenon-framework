package com.example.proto.server;

import com.example.proto.api.GreeterGrpc;
import com.example.proto.api.HelloReply;
import com.example.proto.api.HelloRequest;
import io.grpc.stub.StreamObserver;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.rpc.context.RpcContext;

import java.net.InetAddress;
import java.util.UUID;

/**
 * Protobuf-generated gRPC service implementation registered automatically in etcd on startup.
 *
 * <p>Because it extends {@link GreeterGrpc.GreeterImplBase} (a {@code BindableService}) and is
 * annotated with {@code @Component}, Tenon's gRPC server discovers and registers it alongside any
 * {@code @RpcService} beans on the same port.</p>
 *
 * @author Tang
 */
@Component
public final class GreeterProtoImpl extends GreeterGrpc.GreeterImplBase {

    private final String instanceId = "proto-greeter-" + UUID.randomUUID().toString().substring(0, 8);

    @Override
    public void sayHello(HelloRequest request, StreamObserver<HelloReply> responseObserver) {
        String traceId = RpcContext.get("trace-id");
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            host = "unknown";
        }
        HelloReply reply = HelloReply.newBuilder()
                .setMessage("Hello, " + request.getName() + " from " + instanceId)
                .setTraceId(traceId == null ? "" : traceId)
                .setInstance(instanceId + "@" + host)
                .build();
        responseObserver.onNext(reply);
        responseObserver.onCompleted();
    }
}
