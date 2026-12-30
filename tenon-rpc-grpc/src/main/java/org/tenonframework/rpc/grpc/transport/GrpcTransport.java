package org.tenonframework.rpc.grpc.transport;

import com.google.inject.Inject;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ClientInterceptors;
import io.grpc.ForwardingClientCall;
import io.grpc.ManagedChannel;
import io.grpc.MethodDescriptor;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.netty.NettyChannelBuilder;
import io.grpc.stub.ClientCalls;
import io.grpc.stub.MetadataUtils;
import jakarta.annotation.PreDestroy;
import org.tenonframework.rpc.grpc.server.GrpcServerSecurity;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.codec.GrpcEnvelope;
import org.tenonframework.rpc.grpc.codec.GrpcProtocol;
import org.tenonframework.rpc.grpc.codec.MetadataKeys;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.message.RpcResponse;
import org.tenonframework.rpc.registry.ServiceInstance;
import org.tenonframework.rpc.registry.ServiceRegistry;
import org.tenonframework.rpc.transport.RpcTransport;

import javax.net.ssl.SSLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * gRPC implementation of {@link RpcTransport} using the generic Tenon JSON envelope protocol,
 * plus channel and stub helpers for protobuf-generated gRPC services.
 *
 * <p>Propagated metadata is carried as gRPC {@link Metadata} headers and deadlines are enforced
 * natively through {@link CallOptions#withDeadlineAfter(long, TimeUnit)}.</p>
 *
 * @author Tang
 */
public final class GrpcTransport implements RpcTransport {

    private static final Log LOG = LogFactory.getLog(GrpcTransport.class);

    private final GrpcConfiguration config;
    private final GrpcCodec codec;
    private final Map<String, ManagedChannel> channels = new ConcurrentHashMap<>();
    private final AtomicInteger selector = new AtomicInteger();
    private volatile ServiceRegistry registry;

    /**
     * Creates a transport with resolved gRPC settings.
     * @param config the gRPC configuration
     * @param codec the envelope codec
     */
    @Inject
    public GrpcTransport(GrpcConfiguration config, GrpcCodec codec) {
        this.config = config;
        this.codec = codec;
    }

    /**
     * Optional service registry used to resolve provider instances for outgoing calls.
     * @param registry the registry, when a registry module is on the classpath
     */
    @Inject(optional = true)
    public void setServiceRegistry(ServiceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String name() {
        return "grpc";
    }

    @Override
    public boolean supportsTimeout() {
        return true;
    }

    @Override
    public RpcResponse invoke(RpcRequest request) throws Exception {
        if (!config.isEnabled()) {
            throw new RpcException("DISABLED", "gRPC transport is disabled", false);
        }
        Metadata metadata = toMetadata(request.headers());
        String authorization = GrpcServerSecurity.clientAuthorization(config);
        if (authorization != null) {
            metadata.put(GrpcServerSecurity.authorizationKey(), authorization);
        }
        Channel intercepted = ClientInterceptors.intercept(
                channel(resolveTarget(request.service(), request.group(), request.version())),
                MetadataUtils.newAttachHeadersInterceptor(metadata));
        CallOptions options = CallOptions.DEFAULT.withDeadlineAfter(
                request.timeoutMillis() > 0 ? request.timeoutMillis() : 3000,
                TimeUnit.MILLISECONDS);
        if (config.isGzipEnabled()) {
            options = options.withCompression("gzip");
        }
        try {
            byte[] responseBytes = ClientCalls.blockingUnaryCall(
                    intercepted, GrpcProtocol.INVOKE, options, codec.encodeRequest(request));
            GrpcEnvelope envelope = codec.decodeEnvelope(responseBytes);
            if (envelope.getErrorCode() != null) {
                return RpcResponse.failure(new RpcException(envelope.getErrorCode(),
                        envelope.getErrorMessage(), envelope.isRetryable()));
            }
            return RpcResponse.ok(codec.decodeResult(envelope.getResult(), request.returnType()));
        } catch (StatusRuntimeException e) {
            Status.Code code = e.getStatus().getCode();
            boolean retryable = code == Status.Code.UNAVAILABLE
                    || code == Status.Code.DEADLINE_EXCEEDED
                    || code == Status.Code.RESOURCE_EXHAUSTED;
            throw new RpcException(code.name(), e.getStatus().getDescription(), retryable, e);
        }
    }

    private String resolveTarget(String service, String group, String version) {
        ServiceRegistry current = registry;
        if (current == null || !config.isDiscoveryEnabled()) {
            return config.getClientTarget();
        }
        List<ServiceInstance> instances = current.discover(service, group, version);
        if (instances.isEmpty()) {
            throw new RpcException("UNAVAILABLE",
                    "No provider registered for " + service, true);
        }
        int index = Math.floorMod(selector.getAndIncrement(), instances.size());
        return instances.get(index).address();
    }

    /**
     * Returns the lazily initialized channel for the configured static client target.
     * @return the channel
     */
    public ManagedChannel channel() {
        return channel(config.getClientTarget());
    }

    /**
     * Returns a channel for a protobuf gRPC service, resolving provider instances through the
     * bound {@link ServiceRegistry} when discovery is enabled.
     * @param service the fully qualified protobuf service name (e.g. {@code example.proto.Greeter})
     * @return the channel
     */
    public ManagedChannel channelFor(String service) {
        return channel(resolveTarget(service, "", ""));
    }

    /**
     * Creates a protobuf-generated stub bound to the given service with dynamic {@link RpcContext}
     * metadata propagation and configured compression. Deadlines are applied on the stub with
     * {@code withDeadlineAfter(...)} as usual.
     * @param service the fully qualified protobuf service name
     * @param factory the generated stub constructor, e.g. {@code GreeterGrpc::newBlockingStub}
     * @param <S> the stub type
     * @return the stub
     */
    public <S> S stub(String service, Function<Channel, S> factory) {
        Channel intercepted = ClientInterceptors.intercept(channelFor(service), contextInterceptor());
        return factory.apply(intercepted);
    }

    /**
     * Returns a client interceptor that attaches current {@link RpcContext} metadata on every call
     * and applies configured gzip compression.
     * @return the interceptor
     */
    public ClientInterceptor contextInterceptor() {
        return new ClientInterceptor() {
            @Override
            public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
                    MethodDescriptor<ReqT, RespT> method, CallOptions callOptions, Channel next) {
                return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
                        next.newCall(method, callOptions)) {
                    @Override
                    public void start(Listener<RespT> responseListener, Metadata headers) {
                        for (Map.Entry<String, String> entry : RpcContext.headers().entrySet()) {
                            try {
                                headers.put(MetadataKeys.of(RpcContext.wireKey(entry.getKey())),
                                        entry.getValue());
                            } catch (IllegalArgumentException e) {
                                LOG.warn("Skipping invalid gRPC metadata key: " + entry.getKey());
                            }
                        }
                        String authorization = GrpcServerSecurity.clientAuthorization(config);
                        if (authorization != null) {
                            headers.put(GrpcServerSecurity.authorizationKey(), authorization);
                        }
                        if (config.isGzipEnabled()) {
                            delegate().setMessageCompression(true);
                        }
                        super.start(responseListener, headers);
                    }
                };
            }
        };
    }

    private ManagedChannel channel(String target) {
        return channels.computeIfAbsent(target, this::createChannel);
    }

    private ManagedChannel createChannel(String target) {
        NettyChannelBuilder builder = NettyChannelBuilder.forTarget(target)
                .maxInboundMessageSize(config.getMaxInboundMessageSize());
        if (config.isUseTls()) {
            try {
                builder.sslContext(GrpcServerSecurity.clientSslContext(config));
            } catch (SSLException e) {
                throw new IllegalStateException("Failed to configure gRPC client TLS for " + target, e);
            }
        } else {
            builder.usePlaintext();
        }
        LOG.info("Created gRPC channel targeting " + target + " (tls=" + config.isUseTls() + ")");
        return builder.build();
    }

    private static Metadata toMetadata(Map<String, String> headers) {
        Metadata metadata = new Metadata();
        if (headers == null) {
            return metadata;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            try {
                Metadata.Key<String> key = MetadataKeys.of(entry.getKey());
                metadata.put(key, entry.getValue());
            } catch (IllegalArgumentException e) {
                LOG.warn("Skipping invalid gRPC metadata key: " + entry.getKey());
            }
        }
        return metadata;
    }

    /**
     * Shuts down the gRPC client channel on application shutdown.
     */
    @PreDestroy
    public void close() {
        for (ManagedChannel current : channels.values()) {
            current.shutdown();
            try {
                if (!current.awaitTermination(config.getShutdownTimeoutSeconds(), TimeUnit.SECONDS)) {
                    current.shutdownNow();
                }
            } catch (InterruptedException e) {
                current.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        channels.clear();
    }
}
