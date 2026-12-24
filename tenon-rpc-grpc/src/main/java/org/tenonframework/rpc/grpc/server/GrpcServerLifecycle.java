package org.tenonframework.rpc.grpc.server;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.name.Named;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerServiceDefinition;
import io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.ServerCalls;
import io.grpc.stub.StreamObserver;
import org.tenonframework.context.event.ApplicationListener;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Destroy;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.codec.GrpcEnvelope;
import org.tenonframework.rpc.grpc.codec.GrpcProtocol;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.mark.RpcService;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.registry.ServiceInstance;
import org.tenonframework.rpc.registry.ServiceRegistry;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Starts an embedded gRPC server on {@link ContextRefreshedEvent} and exposes all
 * {@link RpcService} components implementing {@link Remote} interfaces.
 *
 * <p>Incoming metadata is re-bound into a {@link RpcContext} ThreadValue scope before the target
 * method is invoked, so server-side code can access propagated values with
 * {@code RpcContext.get(...)}.</p>
 *
 * @author Tang
 */
public final class GrpcServerLifecycle implements ApplicationListener<ContextRefreshedEvent> {

    private static final Log LOG = LogFactory.getLog(GrpcServerLifecycle.class);

    private final Injector injector;
    private final GrpcConfiguration config;
    private final GrpcCodec codec;
    private final Map<String, ServiceEntry> services = new LinkedHashMap<>();
    private final List<ServiceInstance> registered = new ArrayList<>();
    private volatile ServiceRegistry registry;
    private volatile Server server;

    /**
     * Creates the lifecycle listener.
     * @param injector the Guice injector
     * @param config the gRPC configuration
     * @param codec the envelope codec
     */
    @Inject
    public GrpcServerLifecycle(Injector injector, GrpcConfiguration config, GrpcCodec codec) {
        this.injector = injector;
        this.config = config;
        this.codec = codec;
    }

    /**
     * Optional service registry used to publish discovered {@link RpcService} instances.
     * @param registry the registry, when a registry module is on the classpath
     */
    @Inject(optional = true)
    public void setServiceRegistry(ServiceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Class<ContextRefreshedEvent> getEventType() {
        return ContextRefreshedEvent.class;
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        if (!config.isEnabled() || !config.isServerEnabled()) {
            return;
        }
        discoverServices();
        if (services.isEmpty()) {
            LOG.info("No @RpcService components found; gRPC server not started");
            return;
        }
        ServerServiceDefinition definition = ServerServiceDefinition.builder(GrpcProtocol.SERVICE_NAME)
                .addMethod(GrpcProtocol.INVOKE, handler())
                .build();
        try {
            server = NettyServerBuilder
                    .forAddress(new InetSocketAddress(config.getServerHost(), config.getServerPort()))
                    .maxInboundMessageSize(config.getMaxInboundMessageSize())
                    .addService(definition)
                    .build()
                    .start();
            LOG.info("Tenon gRPC server started on " + config.getServerHost()
                    + ":" + server.getPort() + " with " + services.size() + " service(s)");
            registerServices();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to start Tenon gRPC server on port "
                    + config.getServerPort(), e);
        }
    }

    private void registerServices() {
        ServiceRegistry current = registry;
        if (current == null || !config.isRegistryEnabled()) {
            return;
        }
        String host = resolveAdvertiseHost();
        int port = server.getPort();
        for (ServiceEntry entry : services.values()) {
            Remote remote = entry.remote;
            ServiceInstance instance = ServiceInstance.builder()
                    .service(entry.serviceName)
                    .host(host)
                    .port(port)
                    .group(remote == null ? "" : remote.group())
                    .version(remote == null ? "" : remote.version())
                    .metadata("transport", "grpc")
                    .build();
            current.register(instance);
            registered.add(instance);
            LOG.info("Registered " + instance + " in " + current.name());
        }
    }

    /**
     * Returns the discovered service names.
     * @return the service names
     */
    public Set<String> services() {
        return Collections.unmodifiableSet(services.keySet());
    }

    /**
     * Returns the actual bound port, or {@code -1} when not started.
     * @return the port
     */
    public int port() {
        Server current = server;
        return current == null ? -1 : current.getPort();
    }

    private void discoverServices() {
        services.clear();
        Set<Class<?>> visited = new HashSet<>();
        for (Key<?> key : injector.getAllBindings().keySet()) {
            if (key.getAnnotation() instanceof Named) {
                continue;
            }
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (!raw.isAnnotationPresent(RpcService.class) || !visited.add(raw)) {
                continue;
            }
            Object instance = injector.getInstance(key);
            for (Class<?> interfaceType : allInterfaces(raw)) {
                if (!interfaceType.isAnnotationPresent(Remote.class)) {
                    continue;
                }
                String serviceName = RpcRequest.resolveServiceName(interfaceType);
                Map<String, Method> methods = new LinkedHashMap<>();
                for (Method method : interfaceType.getMethods()) {
                    if (method.isDefault() || method.getDeclaringClass() == Object.class) {
                        continue;
                    }
                    methods.put(method.getName(), method);
                    methods.put(RpcRequest.resolveMethodName(method), method);
                    methods.put(capitalize(method.getName()), method);
                }
                services.put(serviceName, new ServiceEntry(serviceName,
                        interfaceType.getAnnotation(Remote.class), instance, methods));
            }
        }
    }

    private ServerCallHandler<byte[], byte[]> handler() {
        return (call, headers) -> {
            Map<String, String> wire = new LinkedHashMap<>();
            for (String key : headers.keys()) {
                if (key.endsWith(Metadata.BINARY_HEADER_SUFFIX)) {
                    continue;
                }
                Metadata.Key<String> metadataKey = Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER);
                String value = headers.get(metadataKey);
                if (value != null) {
                    wire.put(key, value);
                }
            }
            return ServerCalls.asyncUnaryCall((byte[] request, StreamObserver<byte[]> observer) -> {
                try {
                    observer.onNext(handle(request, wire));
                    observer.onCompleted();
                } catch (RuntimeException e) {
                    observer.onError(e);
                }
            }).startCall(call, headers);
        };
    }

    private byte[] handle(byte[] requestBytes, Map<String, String> metadata) {
        GrpcEnvelope envelope = codec.decodeEnvelope(requestBytes);
        GrpcEnvelope response = new GrpcEnvelope();
        response.setService(envelope.getService());
        response.setMethod(envelope.getMethod());
        response.setHeaders(metadata);
        Map<String, String> logical = logicalHeaders(envelope.getHeaders(), metadata);
        try {
            Object result = RpcContext.callWith(logical, () -> dispatch(envelope));
            response.setResultJson(codec.encodeResult(result));
        } catch (InvocationTargetException e) {
            applyFailure(response, e.getTargetException());
        } catch (Throwable t) {
            applyFailure(response, t);
        }
        return codec.encodeEnvelope(response);
    }

    private Object dispatch(GrpcEnvelope envelope) throws Exception {
        ServiceEntry entry = services.get(envelope.getService());
        if (entry == null) {
            throw new RpcException("UNIMPLEMENTED",
                    "Unknown RPC service: " + envelope.getService(), false);
        }
        Method method = entry.methods.get(envelope.getMethod());
        if (method == null) {
            throw new RpcException("UNIMPLEMENTED",
                    "Unknown RPC method: " + envelope.getService() + "#" + envelope.getMethod(), false);
        }
        Object[] arguments = codec.decodeArguments(envelope.getArgsJson(), method.getParameterTypes());
        return method.invoke(entry.instance, arguments);
    }

    private static Map<String, String> logicalHeaders(Map<String, String> envelopeHeaders,
                                                      Map<String, String> metadata) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            String logical = RpcContext.logicalKey(entry.getKey());
            if (logical != null) {
                result.put(logical, entry.getValue());
            }
        }
        if (envelopeHeaders != null) {
            for (Map.Entry<String, String> entry : envelopeHeaders.entrySet()) {
                String logical = RpcContext.logicalKey(entry.getKey());
                if (logical != null) {
                    result.put(logical, entry.getValue());
                }
            }
        }
        return result;
    }

    private static void applyFailure(GrpcEnvelope response, Throwable failure) {
        if (failure instanceof RpcException) {
            RpcException rpc = (RpcException) failure;
            response.setErrorCode(rpc.status());
            response.setErrorMessage(rpc.getMessage());
            response.setRetryable(rpc.retryable());
        } else if (failure instanceof IllegalArgumentException) {
            response.setErrorCode("INVALID_ARGUMENT");
            response.setErrorMessage(failure.getMessage());
            response.setRetryable(false);
        } else {
            response.setErrorCode("INTERNAL");
            response.setErrorMessage(failure.getMessage() == null
                    ? failure.getClass().getName() : failure.getMessage());
            response.setRetryable(false);
        }
    }

    private static Set<Class<?>> allInterfaces(Class<?> type) {
        Set<Class<?>> result = new HashSet<>();
        Class<?> current = type;
        while (current != null && current != Object.class) {
            Collections.addAll(result, current.getInterfaces());
            current = current.getSuperclass();
        }
        return result;
    }

    private static String capitalize(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private String resolveAdvertiseHost() {
        String configured = config.getAdvertiseHost();
        if (!configured.isEmpty()) {
            return configured;
        }
        if (!"0.0.0.0".equals(config.getServerHost()) && !"::".equals(config.getServerHost())) {
            return config.getServerHost();
        }
        try {
            InetAddress local = InetAddress.getLocalHost();
            if (local != null && !local.isLoopbackAddress() && !local.isAnyLocalAddress()) {
                return local.getHostAddress();
            }
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (!address.isLoopbackAddress() && !address.isLinkLocalAddress()
                            && !address.isAnyLocalAddress() && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            LOG.warn("Unable to detect a non-loopback advertise host: " + e.getMessage());
        }
        return "127.0.0.1";
    }

    /**
     * Unregisters services and stops the embedded gRPC server on application shutdown.
     */
    @Destroy
    public void shutdown() {
        Server current = server;
        if (current == null) {
            return;
        }
        ServiceRegistry currentRegistry = registry;
        if (currentRegistry != null) {
            for (ServiceInstance instance : registered) {
                try {
                    currentRegistry.unregister(instance);
                } catch (RuntimeException e) {
                    LOG.warn("Failed to unregister " + instance + ": " + e.getMessage());
                }
            }
            registered.clear();
        }
        current.shutdown();
        try {
            if (!current.awaitTermination(config.getShutdownTimeoutSeconds(), TimeUnit.SECONDS)) {
                current.shutdownNow();
            }
        } catch (InterruptedException e) {
            current.shutdownNow();
            Thread.currentThread().interrupt();
        }
        server = null;
    }

    /**
     * Bound service implementation and its dispatchable methods.
     *
     * @author Tang
     */
    private static final class ServiceEntry {
        private final String serviceName;
        private final Remote remote;
        private final Object instance;
        private final Map<String, Method> methods;

        private ServiceEntry(String serviceName, Remote remote, Object instance,
                             Map<String, Method> methods) {
            this.serviceName = serviceName;
            this.remote = remote;
            this.instance = instance;
            this.methods = methods;
        }
    }
}
