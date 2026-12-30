package org.tenonframework.rpc.grpc.server;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.name.Named;
import io.grpc.BindableService;
import io.grpc.CompressorRegistry;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.ServerServiceDefinition;
import io.grpc.Status;
import io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.ServerCalls;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import org.tenonframework.context.event.ApplicationListener;
import org.tenonframework.context.event.ContextRefreshedEvent;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.grpc.codec.GrpcCodec;
import org.tenonframework.rpc.grpc.codec.GrpcEnvelope;
import org.tenonframework.rpc.grpc.codec.GrpcProtocol;
import org.tenonframework.rpc.grpc.codec.GzipCompressor;
import org.tenonframework.rpc.grpc.codec.MetadataKeys;
import org.tenonframework.rpc.grpc.config.GrpcConfiguration;
import org.tenonframework.rpc.grpc.mark.RpcService;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.registry.ServiceInstance;
import org.tenonframework.rpc.registry.ServiceRegistry;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Starts an embedded gRPC server on {@link ContextRefreshedEvent} and exposes both
 * {@link RpcService} components implementing {@link Remote} interfaces and protobuf-generated
 * {@link BindableService} implementations (typically annotated with {@code @Component}).
 *
 * <p>Both service styles share the same port, business executor, compression, registry and
 * shutdown lifecycle. Incoming metadata is re-bound into a {@link RpcContext} ThreadValue scope
 * before service methods are invoked, so server-side code can access propagated values with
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
    private final Map<String, BindableService> protoServices = new LinkedHashMap<>();
    private final List<ServiceInstance> registered = new ArrayList<>();
    private volatile ServiceRegistry registry;
    private volatile GrpcServerAuthInterceptor authInterceptor;
    private volatile Server server;
    private volatile ExecutorService businessExecutor;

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

    /**
     * Optional custom authentication interceptor used to protect the embedded gRPC server.
     * @param authInterceptor the interceptor, when contributed by the application
     */
    @Inject(optional = true)
    public void setAuthInterceptor(GrpcServerAuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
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
        GrpcServerSecurity.validateServerSecurity(config, authInterceptor != null);
        discoverServices();
        discoverProtoServices();
        if (services.isEmpty() && protoServices.isEmpty()) {
            LOG.info("No @RpcService or BindableService components found; gRPC server not started");
            return;
        }
        try {
            NettyServerBuilder builder = NettyServerBuilder
                    .forAddress(new InetSocketAddress(config.getServerHost(), config.getServerPort()))
                    .maxInboundMessageSize(config.getMaxInboundMessageSize());
            if (config.hasServerTls()) {
                builder.sslContext(GrpcServerSecurity.serverSslContext(config));
            }
            if (config.hasServerAuthToken()) {
                builder.intercept(GrpcServerSecurity.tokenInterceptor(config.getServerAuthToken()));
            }
            if (authInterceptor != null) {
                builder.intercept(authInterceptor);
            }
            builder.intercept(new RpcContextServerInterceptor());
            if (!services.isEmpty()) {
                ServerServiceDefinition definition = ServerServiceDefinition
                        .builder(GrpcProtocol.SERVICE_NAME)
                        .addMethod(GrpcProtocol.INVOKE, handler())
                        .build();
                builder.addService(definition);
            }
            for (BindableService service : protoServices.values()) {
                builder.addService(service);
            }
            ExecutorService executor = createBusinessExecutor();
            if (executor != null) {
                builder.executor(executor);
                businessExecutor = executor;
            }
            if (config.isGzipEnabled()) {
                CompressorRegistry compressors = CompressorRegistry.newEmptyInstance();
                compressors.register(GzipCompressor.INSTANCE);
                builder.compressorRegistry(compressors);
            }
            server = builder.build().start();
            LOG.info("Tenon gRPC server started on " + config.getServerHost()
                    + ":" + server.getPort() + " with " + services.size()
                    + " envelope service(s), " + protoServices.size()
                    + " proto service(s), executor=" + config.getServerExecutor()
                    + ", compression=" + config.getCompression());
            registerServices();
        } catch (Exception e) {
            shutdownBusinessExecutor();
            throw new IllegalStateException("Failed to start Tenon gRPC server on port "
                    + config.getServerPort(), e);
        }
    }

    private ExecutorService createBusinessExecutor() {
        String mode = config.getServerExecutor();
        if ("direct".equals(mode)) {
            LOG.warn("gRPC server executor is 'direct': business methods will run on Netty EventLoop threads");
            return null;
        }
        if ("virtual".equals(mode)) {
            try {
                ExecutorService virtual = (ExecutorService) Executors.class
                        .getMethod("newVirtualThreadPerTaskExecutor").invoke(null);
                LOG.info("Using virtual threads for gRPC business methods");
                return virtual;
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOG.info("Virtual threads unavailable; falling back to bounded gRPC business pool");
            }
        }
        return createFixedExecutor();
    }

    private ExecutorService createFixedExecutor() {
        int threads = config.getServerExecutorThreads() > 0
                ? config.getServerExecutorThreads()
                : Math.max(16, Runtime.getRuntime().availableProcessors() * 2);
        AtomicInteger sequence = new AtomicInteger();
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "tenon-rpc-grpc-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                threads, threads, 60L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), factory);
        pool.allowCoreThreadTimeOut(true);
        LOG.info("Using " + threads + " fixed threads for gRPC business methods");
        return pool;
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
        for (Map.Entry<String, BindableService> entry : protoServices.entrySet()) {
            ServiceInstance instance = ServiceInstance.builder()
                    .service(entry.getKey())
                    .host(host)
                    .port(port)
                    .metadata("transport", "grpc")
                    .metadata("protocol", "proto")
                    .build();
            current.register(instance);
            registered.add(instance);
            LOG.info("Registered " + instance + " in " + current.name());
        }
    }

    /**
     * Returns the discovered envelope service names.
     * @return the service names
     */
    public Set<String> services() {
        return Collections.unmodifiableSet(services.keySet());
    }

    /**
     * Returns the discovered protobuf service names.
     * @return the service names
     */
    public Set<String> protoServices() {
        return Collections.unmodifiableSet(protoServices.keySet());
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
                Map<String, RpcMethod> methods = new LinkedHashMap<>();
                for (Method method : interfaceType.getMethods()) {
                    if (method.isDefault() || method.getDeclaringClass() == Object.class) {
                        continue;
                    }
                    RpcMethod compiled = compile(method, instance);
                    methods.put(method.getName(), compiled);
                    methods.put(RpcRequest.resolveMethodName(method), compiled);
                    methods.put(capitalize(method.getName()), compiled);
                }
                services.put(serviceName, new ServiceEntry(serviceName,
                        interfaceType.getAnnotation(Remote.class), instance, methods));
            }
        }
    }

    private void discoverProtoServices() {
        protoServices.clear();
        Set<Class<?>> visited = new HashSet<>();
        for (Key<?> key : injector.getAllBindings().keySet()) {
            if (key.getAnnotation() instanceof Named) {
                continue;
            }
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (raw.isInterface() || Modifier.isAbstract(raw.getModifiers())
                    || !BindableService.class.isAssignableFrom(raw) || !visited.add(raw)) {
                continue;
            }
            Object instance = injector.getInstance(key);
            if (instance instanceof BindableService) {
                BindableService service = (BindableService) instance;
                String name = service.bindService().getServiceDescriptor().getName();
                protoServices.put(name, service);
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
                try {
                    String value = headers.get(MetadataKeys.of(key));
                    if (value != null) {
                        wire.put(key, value);
                    }
                } catch (IllegalArgumentException e) {
                    LOG.debug("Skipping invalid gRPC header: " + key);
                }
            }
            return ServerCalls.asyncUnaryCall((byte[] request, StreamObserver<byte[]> observer) -> {
                try {
                    observer.onNext(handle(request, wire));
                    observer.onCompleted();
                } catch (RuntimeException e) {
                    LOG.error("gRPC envelope invocation failed", e);
                    observer.onError(Status.INTERNAL.withDescription("internal error")
                            .asRuntimeException());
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
            response.setResult(codec.toJsonNode(result));
        } catch (Throwable t) {
            LOG.error("RPC invocation failed for " + envelope.getService()
                    + "#" + envelope.getMethod(), t);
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
        RpcMethod method = entry.methods.get(envelope.getMethod());
        if (method == null) {
            throw new RpcException("UNIMPLEMENTED",
                    "Unknown RPC method: " + envelope.getService() + "#" + envelope.getMethod(), false);
        }
        Object[] arguments = codec.decodeArguments(envelope.getArgs(), method.parameterTypes());
        return method.invoke(arguments);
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
            response.setErrorMessage("invalid argument");
            response.setRetryable(false);
        } else {
            response.setErrorCode("INTERNAL");
            response.setErrorMessage("internal error");
            response.setRetryable(false);
        }
    }

    /**
     * Re-binds propagated metadata into a {@link RpcContext} scope around protobuf service calls.
     * Scoped values do not cross executor boundaries automatically on Java 25, so each listener
     * callback is wrapped on the thread that executes it.
     */
    private static final class RpcContextServerInterceptor implements ServerInterceptor {

        @Override
        public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
                ServerCall<ReqT, RespT> call, Metadata headers,
                ServerCallHandler<ReqT, RespT> next) {
            Map<String, String> logical = new LinkedHashMap<>();
            for (String key : headers.keys()) {
                if (key.endsWith(Metadata.BINARY_HEADER_SUFFIX)) {
                    continue;
                }
                String logicalKey = RpcContext.logicalKey(key);
                if (logicalKey == null) {
                    continue;
                }
                try {
                    String value = headers.get(MetadataKeys.of(key));
                    if (value != null) {
                        logical.put(logicalKey, value);
                    }
                } catch (IllegalArgumentException e) {
                    LOG.debug("Skipping invalid gRPC header: " + key);
                }
            }
            return scoped(logical, () -> scopedHandler(logical, next).startCall(call, headers));
        }

        private <ReqT, RespT> ServerCallHandler<ReqT, RespT> scopedHandler(
                Map<String, String> logical, ServerCallHandler<ReqT, RespT> next) {
            return (call, headers) -> {
                ServerCall.Listener<ReqT> delegate = scoped(logical,
                        () -> next.startCall(call, headers));
                return new ServerCall.Listener<ReqT>() {
                    @Override
                    public void onMessage(ReqT message) {
                        scoped(logical, () -> {
                            delegate.onMessage(message);
                            return null;
                        });
                    }

                    @Override
                    public void onHalfClose() {
                        scoped(logical, () -> {
                            delegate.onHalfClose();
                            return null;
                        });
                    }

                    @Override
                    public void onCancel() {
                        scoped(logical, () -> {
                            delegate.onCancel();
                            return null;
                        });
                    }

                    @Override
                    public void onComplete() {
                        scoped(logical, () -> {
                            delegate.onComplete();
                            return null;
                        });
                    }

                    @Override
                    public void onReady() {
                        scoped(logical, () -> {
                            delegate.onReady();
                            return null;
                        });
                    }
                };
            };
        }

        private static <T> T scoped(Map<String, String> logical, Callable<T> task) {
            try {
                return RpcContext.callWith(logical, task);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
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
    @PreDestroy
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
        shutdownBusinessExecutor();
    }

    private void shutdownBusinessExecutor() {
        ExecutorService executor = businessExecutor;
        if (executor == null) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(config.getShutdownTimeoutSeconds(), TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        businessExecutor = null;
    }

    private static RpcMethod compile(Method method, Object instance) {
        MethodHandle spreader = null;
        try {
            MethodHandle bound = MethodHandles.lookup().unreflect(method).bindTo(instance);
            MethodType type = bound.type();
            MethodType objectParams = MethodType.methodType(type.returnType(),
                    Collections.nCopies(type.parameterCount(), Object.class));
            spreader = bound.asType(objectParams)
                    .asSpreader(Object[].class, type.parameterCount())
                    .asType(MethodType.methodType(Object.class, Object[].class));
        } catch (IllegalAccessException | RuntimeException e) {
            LOG.debug("MethodHandle unavailable for " + method + ", using reflection: "
                    + e.getMessage());
        }
        return new RpcMethod(method, instance, spreader);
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
        private final Map<String, RpcMethod> methods;

        private ServiceEntry(String serviceName, Remote remote, Object instance,
                             Map<String, RpcMethod> methods) {
            this.serviceName = serviceName;
            this.remote = remote;
            this.instance = instance;
            this.methods = methods;
        }
    }

    /**
     * Precompiled method call site avoiding reflection on the invocation hot path.
     *
     * @author Tang
     */
    private static final class RpcMethod {
        private final Method method;
        private final Object instance;
        private final MethodHandle spreader;

        private RpcMethod(Method method, Object instance, MethodHandle spreader) {
            this.method = method;
            this.instance = instance;
            this.spreader = spreader;
        }

        private Class<?>[] parameterTypes() {
            return method.getParameterTypes();
        }

        private Object invoke(Object[] arguments) throws Exception {
            try {
                return spreader != null
                        ? (Object) spreader.invokeExact(arguments)
                        : method.invoke(instance, arguments);
            } catch (java.lang.reflect.InvocationTargetException e) {
                Throwable cause = e.getTargetException();
                if (cause instanceof Exception) {
                    throw (Exception) cause;
                }
                if (cause instanceof Error) {
                    throw (Error) cause;
                }
                throw new RuntimeException(cause);
            } catch (Exception e) {
                throw e;
            } catch (Error e) {
                throw e;
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        }
    }
}
