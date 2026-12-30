package org.tenonframework.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.tenonframework.context.ConfigurableAppContext;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.config.ServerConfig;
import org.tenonframework.web.adapt.ArgumentResolver;
import org.tenonframework.web.adapt.CompiledRoute;
import org.tenonframework.web.codec.JacksonObjectMapperFactory;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.intercept.InterceptorChain;
import org.tenonframework.web.route.DynamicRouteRegistry;
import org.tenonframework.web.route.ResourceScanner;
import org.tenonframework.web.route.Route;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.web.validation.ArgumentValidator;
import org.tenonframework.web.validation.CompositeArgumentValidator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared lifecycle and MVC compilation for all container providers.
 *
 * <p>Subclasses only bind their native socket/listener ({@link #doStart()}) and stop it
 * ({@link #doStop()}); requests execute directly on the container's own worker threads.</p>
 *
 * @author Tang
 */
public abstract class AbstractServer implements Server {

    private static final Log LOG = LogFactory.getLog(AbstractServer.class);

    protected final ServerOptions options;
    protected final MultipartConfig multipartConfig;
    protected final SerializationConfig serializationConfig;
    protected final ServerConfig serverConfig;
    protected volatile RequestDispatcher dispatcher;

    private volatile List<ServerExtension<?>> extensions = Collections.emptyList();
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final AtomicBoolean contextClosed = new AtomicBoolean();
    private final AtomicBoolean shutdownHookRegistered = new AtomicBoolean();
    private final CountDownLatch stoppedLatch = new CountDownLatch(1);
    private final Object routeLock = new Object();
    private final DynamicRouteRegistry routeRegistry;
    private volatile DynamicRoutes dynamicRoutes;
    private volatile Set<String> staticRouteKeys;

    /**
     * Creates a server from resolved options.
     * @param options the server options
     */
    protected AbstractServer(ServerOptions options) {
        this.options = options == null ? ServerOptions.builder().build() : options;
        this.multipartConfig = this.options.multipartConfig();
        this.serializationConfig = this.options.serializationConfig();
        this.serverConfig = this.options.serverConfig();
        this.routeRegistry = this.options.dynamicRouteRegistry() == null
                ? new DynamicRouteRegistry() : this.options.dynamicRouteRegistry();
    }

    /**
     * Starts the native container listener. Called once from {@link #startInternal()}.
     */
    protected abstract void doStart();

    /**
     * Stops the container and waits for in-flight requests to complete.
     */
    protected abstract void doStop();

    /**
     * Returns the optional extensions discovered for this provider. The same extension instances
     * are shared between {@link #doStart()} and {@link #doStop()}.
     * @param <T> the container-specific handle type
     * @return the extensions, never {@code null}
     */
    protected final <T> List<ServerExtension<T>> extensions() {
        return ServerExtensions.cast(extensions);
    }

    /** @return the provider name for startup diagnostics */
    @Override
    public String name() {
        return getClass().getSimpleName();
    }

    @Override
    public void start() throws InterruptedException {
        startInternal();
        stoppedLatch.await();
    }

    @Override
    public void startAsync() {
        startInternal();
    }

    /**
     * Compiles the MVC route table and starts the native listener exactly once.
     */
    protected final synchronized void startInternal() {
        if (dispatcher != null) {
            return;
        }
        ConfigurableAppContext appContext = options.appContext();
        RouteTrie routes = appContext == null ? new RouteTrie()
                : new ResourceScanner(appContext).buildRoutes();
        List<Interceptor> interceptors = appContext == null ? Collections.emptyList()
                : appContext.getBeansOfType(Interceptor.class);
        interceptors.sort(Comparator.comparingInt(Interceptor::order));
        List<RequestFilter> requestFilters = appContext == null ? Collections.emptyList()
                : appContext.getBeansOfType(RequestFilter.class);
        requestFilters.sort(Comparator.comparingInt(RequestFilter::order));
        List<ArgumentValidator> validators = appContext == null ? Collections.emptyList()
                : appContext.getBeansOfType(ArgumentValidator.class);
        ArgumentValidator argumentValidator = validators.isEmpty()
                ? null : new CompositeArgumentValidator(validators);

        ObjectMapper mapper = JacksonObjectMapperFactory.create(serializationConfig);
        ArgumentResolver resolver = new ArgumentResolver(mapper, argumentValidator);
        Interceptor[] staticInterceptors = InterceptorChain.compileStatic(interceptors);
        Interceptor[] dynamicInterceptors = InterceptorChain.compileDynamic(interceptors);
        Map<Route, CompiledRoute> compiled = new IdentityHashMap<>();
        for (Route route : routes.allRoutes()) {
            compiled.put(route, new CompiledRoute(route, resolver, argumentValidator,
                    staticInterceptors, dynamicInterceptors));
        }
        DynamicRoutes dynamic = dynamicRoutes();
        synchronized (routeLock) {
            dynamic.activate(resolver, argumentValidator, staticInterceptors, dynamicInterceptors);
            routeRegistry.update(dynamic.allRoutes());
        }
        dispatcher = new RequestDispatcher(routes, compiled, mapper, resolver, interceptors,
                requestFilters, multipartConfig, options.proxyTrustConfig(), dynamic);
        LOG.info("Multipart settings: " + multipartConfig);
        LOG.info("Server provider: " + name());
        extensions = ServerExtensions.load(name());
        try {
            doStart();
        } catch (RuntimeException e) {
            stop();
            throw e;
        }
        LOG.info("Tenon server started on port " + boundPort() + " (" + name() + ")");
        if (shutdownHookRegistered.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "tenon-server-shutdown"));
        }
    }

    @Override
    public final synchronized void stop() {
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        // Stop the container first so in-flight requests finish on their worker threads,
        // then run shutdown callbacks while host beans are still available, and finally close
        // AppContext so @PreDestroy callbacks fire after all requests are drained.
        doStop();
        for (Runnable callback : options.shutdownCallbacks()) {
            try {
                callback.run();
            } catch (Throwable t) {
                LOG.warn("Shutdown callback failed: " + t.getMessage(), t);
            }
        }
        ConfigurableAppContext appContext = options.appContext();
        if (contextClosed.compareAndSet(false, true) && appContext != null) {
            appContext.close();
        }
        stoppedLatch.countDown();
    }

    @Override
    public void registerRoutes(String owner, Object... controllers) {
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("Route owner must not be blank");
        }
        List<Route> scanned = new ArrayList<>();
        if (controllers != null) {
            for (Object controller : controllers) {
                if (controller != null) {
                    scanned.addAll(ResourceScanner.scanController(controller));
                }
            }
        }
        synchronized (routeLock) {
            DynamicRoutes routes = dynamicRoutes();
            routes.replaceOwner(owner, scanned);
            routeRegistry.update(routes.allRoutes());
        }
    }

    @Override
    public void unregisterRoutes(String owner) {
        if (owner == null) {
            return;
        }
        synchronized (routeLock) {
            DynamicRoutes routes = dynamicRoutes;
            if (routes == null) {
                return;
            }
            routes.removeOwner(owner);
            routeRegistry.update(routes.allRoutes());
        }
    }

    private DynamicRoutes dynamicRoutes() {
        DynamicRoutes routes = dynamicRoutes;
        if (routes == null) {
            synchronized (routeLock) {
                routes = dynamicRoutes;
                if (routes == null) {
                    routes = new DynamicRoutes(this::staticRouteKeys);
                    dynamicRoutes = routes;
                }
            }
        }
        return routes;
    }

    private Set<String> staticRouteKeys() {
        Set<String> keys = staticRouteKeys;
        if (keys == null) {
            Set<String> computed = new HashSet<>();
            ConfigurableAppContext appContext = options.appContext();
            if (appContext != null) {
                for (Route route : new ResourceScanner(appContext).buildRoutes().allRoutes()) {
                    computed.add(route.getHttpMethod() + " " + route.getPath());
                }
            }
            keys = Collections.unmodifiableSet(computed);
            staticRouteKeys = keys;
        }
        return keys;
    }
}
