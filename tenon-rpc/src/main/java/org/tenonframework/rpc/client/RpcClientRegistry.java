package org.tenonframework.rpc.client;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Provider;
import org.tenonframework.rpc.config.RpcConfiguration;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.mark.Remote;
import org.tenonframework.rpc.retry.RpcInvoker;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry that creates and caches proxies for {@link Remote} interfaces.
 *
 * <p>The registry resolves the {@link org.tenonframework.rpc.transport.RpcTransport} lazily so
 * that {@code tenon-rpc} alone can stay on the classpath without a concrete transport bound.
 * Obtain a client either by declaring a field of a {@code @Remote} interface type in a Tenon
 * component (injected automatically by {@code RpcModule}) or by calling {@link #get(Class)}.</p>
 *
 * @author Tang
 */
public final class RpcClientRegistry {

    private final Injector injector;
    private final Provider<RpcInvoker> invokerProvider;
    private final Map<Class<?>, Object> clients = new ConcurrentHashMap<>();

    /**
     * Creates a new registry backed by the Guice injector.
     * @param injector the injector
     * @param invokerProvider the lazy invoker provider
     */
    @Inject
    public RpcClientRegistry(Injector injector, Provider<RpcInvoker> invokerProvider) {
        this.injector = injector;
        this.invokerProvider = invokerProvider;
    }

    /**
     * Returns the cached proxy for a {@link Remote} interface.
     * @param type the remote interface
     * @param <T> the interface type
     * @return the proxy
     */
    public <T> T get(Class<T> type) {
        if (type == null || !type.isAnnotationPresent(Remote.class)) {
            throw new IllegalArgumentException("Expected an interface annotated with @Remote: " + type);
        }
        RpcConfiguration config = injector.getInstance(RpcConfiguration.class);
        if (!config.isEnabled()) {
            throw new IllegalStateException("RPC is disabled by rpc.enabled=false");
        }
        Object client = clients.computeIfAbsent(type, key -> RpcProxyFactory.create(key, invoker()));
        return type.cast(client);
    }

    /**
     * Returns the shared invoker, resolving the transport on first use.
     * @return the invoker
     */
    public RpcInvoker invoker() {
        try {
            return invokerProvider.get();
        } catch (RuntimeException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            if (cause.getMessage() != null && cause.getMessage().contains("RpcTransport")) {
                throw new RpcException("NO_TRANSPORT",
                        "No RpcTransport is bound; add a transport module such as tenon-rpc-grpc", cause);
            }
            throw e;
        }
    }
}
