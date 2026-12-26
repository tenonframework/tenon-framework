package org.tenonframework.web;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.IoHandlerFactory;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.ServerChannel;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollIoHandler;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.kqueue.KQueue;
import io.netty.channel.kqueue.KQueueIoHandler;
import io.netty.channel.kqueue.KQueueServerSocketChannel;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.stream.ChunkedWriteHandler;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.codec.HttpHandler;
import org.tenonframework.web.codec.QueueTimeoutExecutor;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.config.ShutdownConfig;
import org.tenonframework.web.config.WebConfig;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.pipeline.ChannelPipelineCustomizer;
import org.tenonframework.web.validation.ArgumentValidator;
import org.tenonframework.web.validation.CompositeArgumentValidator;
import org.tenonframework.web.route.ResourceScanner;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.context.ConfigurableAppContext;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Netty-based HTTP server that bootstraps the JAX-RS style web layer.
 *
 * @author Tang
 */
public final class TenonServer {

    private static final Log LOG = LogFactory.getLog(TenonServer.class);

    private final int port;
    private final ConfigurableAppContext appContext;
    private final int bizThreads;
    private final boolean virtualThreads;
    private final MultipartConfig multipartConfig;
    private final SerializationConfig serializationConfig;
    private final ShutdownConfig shutdownConfig;

    /** Default grace period (seconds) for in-flight business tasks to finish during shutdown. */
    public static final int DEFAULT_DRAIN_TIMEOUT_SECONDS = ShutdownConfig.DEFAULT_DRAIN_TIMEOUT_SECONDS;
    /** Default queue capacity factor applied to the business thread count. */
    public static final int DEFAULT_BIZ_QUEUE_CAPACITY_FACTOR = 10;
    /** Minimum automatic business queue capacity for small thread pools. */
    public static final int MIN_BIZ_QUEUE_CAPACITY = 100;
    /** Default maximum wait time in the business queue before failing fast (milliseconds). */
    public static final long DEFAULT_BIZ_QUEUE_TIMEOUT_MILLIS = 2000L;

    private final int bizQueueCapacity;
    private final long bizQueueTimeoutMillis;
    private final AtomicBoolean shutdownHookRegistered = new AtomicBoolean();
    private final AtomicBoolean contextClosed = new AtomicBoolean();
    private final AtomicBoolean stopped = new AtomicBoolean();
    /** Shared with every HttpHandler; flipped to false first so no new work enters the pool. */
    private final AtomicBoolean accepting = new AtomicBoolean(true);
    private volatile Channel serverChannel;
    private volatile EventLoopGroup boss;
    private volatile EventLoopGroup worker;
    private volatile ExecutorService businessPool;

    /**
     * Creates a new TenonServer with default multipart settings.
     * @param port the port
     * @param appContext the appContext
     */
    public TenonServer(int port, ConfigurableAppContext appContext) {
        this(port, appContext, Runtime.getRuntime().availableProcessors() * 2,
                new MultipartConfig());
    }

    /**
     * Creates a new TenonServer with default multipart settings.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads the bizThreads
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads) {
        this(port, appContext, bizThreads, new MultipartConfig());
    }

    /**
     * Creates a new TenonServer.
     * @param port the port
     * @param appContext the appContext
     * @param multipartConfig the multipart upload configuration
     */
    public TenonServer(int port, ConfigurableAppContext appContext, MultipartConfig multipartConfig) {
        this(port, appContext, Runtime.getRuntime().availableProcessors() * 2, multipartConfig);
    }

    /**
     * Creates a new TenonServer.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads the bizThreads
     * @param multipartConfig the multipart upload configuration
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig) {
        this(port, appContext, bizThreads, multipartConfig, false);
    }

    /**
     * Creates a new TenonServer.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param multipartConfig the multipart upload configuration
     * @param virtualThreads whether business tasks run on virtual threads
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads) {
        this(port, appContext, bizThreads, multipartConfig, virtualThreads,
                new SerializationConfig());
    }

    /**
     * Creates a new TenonServer from the resolved web configuration.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param webConfig the web-layer configuration
     * @param virtualThreads whether business tasks run on virtual threads
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       WebConfig webConfig, boolean virtualThreads) {
        this(port, appContext, bizThreads, webConfig, new ShutdownConfig(), virtualThreads);
    }

    /**
     * Creates a new TenonServer from the resolved web and shutdown configuration.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param webConfig the web-layer configuration
     * @param shutdownConfig the graceful-shutdown timeout configuration
     * @param virtualThreads whether business tasks run on virtual threads
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       WebConfig webConfig, ShutdownConfig shutdownConfig, boolean virtualThreads) {
        this(port, appContext, bizThreads, webConfig, shutdownConfig, virtualThreads,
                0, DEFAULT_BIZ_QUEUE_TIMEOUT_MILLIS);
    }

    /**
     * Creates a new TenonServer with explicit business queue bounds.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param webConfig the web-layer configuration
     * @param shutdownConfig the graceful-shutdown timeout configuration
     * @param virtualThreads whether business tasks run on virtual threads
     * @param bizQueueCapacity bounded business queue capacity; non-positive uses the automatic default
     * @param bizQueueTimeoutMillis maximum queue wait in milliseconds; {@code 0} disables the check
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       WebConfig webConfig, ShutdownConfig shutdownConfig, boolean virtualThreads,
                       int bizQueueCapacity, long bizQueueTimeoutMillis) {
        this(port, appContext, bizThreads,
                webConfig == null ? new MultipartConfig() : webConfig.getMultipart(),
                virtualThreads,
                webConfig == null ? new SerializationConfig() : webConfig.getSerialization(),
                shutdownConfig, bizQueueCapacity, bizQueueTimeoutMillis);
    }

    /**
     * Creates a new TenonServer with explicit multipart and serialization settings.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param multipartConfig the multipart upload configuration
     * @param virtualThreads whether business tasks run on virtual threads
     * @param serializationConfig the JSON serialization configuration
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads,
                       SerializationConfig serializationConfig) {
        this(port, appContext, bizThreads, multipartConfig, virtualThreads,
                serializationConfig, new ShutdownConfig());
    }

    /**
     * Creates a new TenonServer with an explicit business-pool drain timeout.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param multipartConfig the multipart upload configuration
     * @param virtualThreads whether business tasks run on virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param drainTimeoutSeconds grace period for in-flight tasks to finish on shutdown
     * @deprecated Use {@link #TenonServer(int, ConfigurableAppContext, int, MultipartConfig, boolean,
     * SerializationConfig, ShutdownConfig)} to configure all shutdown timeouts.
     */
    @Deprecated
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads,
                       SerializationConfig serializationConfig, int drainTimeoutSeconds) {
        this(port, appContext, bizThreads, multipartConfig, virtualThreads,
                serializationConfig, withDrainTimeout(drainTimeoutSeconds));
    }

    /**
     * Creates a new TenonServer with explicit multipart, serialization and shutdown settings.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param multipartConfig the multipart upload configuration
     * @param virtualThreads whether business tasks run on virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param shutdownConfig the graceful-shutdown timeout configuration
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads,
                       SerializationConfig serializationConfig, ShutdownConfig shutdownConfig) {
        this(port, appContext, bizThreads, multipartConfig, virtualThreads,
                serializationConfig, shutdownConfig, 0, DEFAULT_BIZ_QUEUE_TIMEOUT_MILLIS);
    }

    /**
     * Creates a new TenonServer with explicit multipart, serialization, shutdown and queue settings.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads maximum concurrent business tasks
     * @param multipartConfig the multipart upload configuration
     * @param virtualThreads whether business tasks run on virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param shutdownConfig the graceful-shutdown timeout configuration
     * @param bizQueueCapacity bounded business queue capacity; non-positive uses the automatic default
     * @param bizQueueTimeoutMillis maximum queue wait in milliseconds; {@code 0} disables the check
     */
    public TenonServer(int port, ConfigurableAppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads,
                       SerializationConfig serializationConfig, ShutdownConfig shutdownConfig,
                       int bizQueueCapacity, long bizQueueTimeoutMillis) {
        this.port = port;
        this.appContext = appContext;
        this.bizThreads = Math.max(1, bizThreads);
        this.virtualThreads = virtualThreads;
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
        this.serializationConfig = serializationConfig == null
                ? new SerializationConfig() : serializationConfig;
        this.shutdownConfig = shutdownConfig == null ? new ShutdownConfig() : shutdownConfig;
        this.bizQueueCapacity = bizQueueCapacity > 0 ? bizQueueCapacity
                : Math.max(MIN_BIZ_QUEUE_CAPACITY, this.bizThreads * DEFAULT_BIZ_QUEUE_CAPACITY_FACTOR);
        this.bizQueueTimeoutMillis = Math.max(0L, bizQueueTimeoutMillis);
    }

    /**
     * Builds a shutdown configuration with only the drain timeout overridden, for the legacy
     * constructor that accepts a single timeout value.
     * @param drainTimeoutSeconds the drain timeout
     * @return the shutdown configuration
     */
    private static ShutdownConfig withDrainTimeout(int drainTimeoutSeconds) {
        ShutdownConfig config = new ShutdownConfig();
        config.setDrainTimeoutSeconds(drainTimeoutSeconds);
        return config;
    }

    /**
     * Creates a thread factory that assigns readable names to business threads.
     * @return the result
     */
    private ThreadFactory namedFactory() {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, "tenon-biz-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
    }

    /**
     * Creates the executor used for business logic. Virtual threads are created reflectively
     * so the framework can still be compiled with Java 17 as the baseline.
     * @return the business executor
     */
    private ExecutorService createBusinessPool() {
        if (!virtualThreads) {
            return new QueueTimeoutExecutor(bizThreads, bizQueueCapacity,
                    bizQueueTimeoutMillis, namedFactory());
        }
        if (Runtime.version().feature() < 21) {
            throw new IllegalStateException("Virtual threads require Java 21 or later; current runtime is "
                    + Runtime.version().feature());
        }
        try {
            Class<?> threadType = Class.forName("java.lang.Thread");
            Object builder = threadType.getMethod("ofVirtual").invoke(null);
            Class<?> builderType = Class.forName("java.lang.Thread$Builder");
            builder = builderType.getMethod("name", String.class, long.class)
                    .invoke(builder, "tenon-biz-", 1L);
            ThreadFactory factory = (ThreadFactory) builderType.getMethod("factory").invoke(builder);
            Method newExecutor = Executors.class.getMethod("newThreadPerTaskExecutor", ThreadFactory.class);
            return (ExecutorService) newExecutor.invoke(null, factory);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create virtual thread executor", e);
        }
    }

    /**
     * Starts the HTTP server and blocks until the server channel closes.
     * @throws InterruptedException if the wait is interrupted
     */
    public void start() throws InterruptedException {
        startAsync();
        try {
            serverChannel.closeFuture().sync();
        } finally {
            stop();
        }
    }

    /**
     * A resolved transport: event loop handler factory, matching server channel and diagnostics name.
     * Netty 4.2 deprecated the transport-specific event loop groups in favour of
     * {@link MultiThreadIoEventLoopGroup} configured with an {@link IoHandlerFactory}.
     * @param handlerFactory creates one {@code IoHandler} per event loop
     * @param channelType the server channel class compatible with the handler factory
     * @param name transport name for startup diagnostics
     */
    private record Transport(IoHandlerFactory handlerFactory,
                             Class<? extends ServerChannel> channelType, String name) {
    }

    /**
     * Resolves the native transport available on this platform once, falling back to NIO.
     * @return the selected transport
     */
    private static Transport resolveTransport() {
        if (KQueue.isAvailable()) {
            return new Transport(KQueueIoHandler.newFactory(), KQueueServerSocketChannel.class, "kqueue");
        }
        if (Epoll.isAvailable()) {
            return new Transport(EpollIoHandler.newFactory(), EpollServerSocketChannel.class, "epoll");
        }
        return new Transport(NioIoHandler.newFactory(), NioServerSocketChannel.class, "nio");
    }

    /**
     * Creates an event loop group for the resolved transport.
     * @param threads number of event loop threads
     * @param factory the {@code IoHandler} factory of the selected transport
     * @return a new event loop group
     */
    private static EventLoopGroup newEventLoopGroup(int threads, IoHandlerFactory factory) {
        return new MultiThreadIoEventLoopGroup(threads, factory);
    }

    /**
     * Starts the HTTP server without blocking the caller.
     * @return the bound server channel
     */
    public synchronized Channel startAsync() {
        if (serverChannel != null) {
            return serverChannel;
        }
        RouteTrie routes = new ResourceScanner(appContext).buildRoutes();
        List<Interceptor> interceptors = appContext.getBeansOfType(Interceptor.class);
        interceptors.sort(Comparator.comparingInt(Interceptor::order));
        List<RequestFilter> requestFilters = appContext.getBeansOfType(RequestFilter.class);
        requestFilters.sort(Comparator.comparingInt(RequestFilter::order));
        List<ArgumentValidator> validators = appContext.getBeansOfType(ArgumentValidator.class);
        ArgumentValidator argumentValidator = validators.isEmpty()
                ? null : new CompositeArgumentValidator(validators);
        List<ChannelPipelineCustomizer> pipelineCustomizers =
                appContext.getBeansOfType(ChannelPipelineCustomizer.class);
        pipelineCustomizers.sort(Comparator.comparingInt(ChannelPipelineCustomizer::order));
        ExecutorService pool = createBusinessPool();
        Semaphore concurrencyLimiter = virtualThreads ? new Semaphore(bizThreads, true) : null;
        int maxRequestSize = (int) Math.min(multipartConfig.getMaxRequestSize(), Integer.MAX_VALUE);
        LOG.info("Business executor: " + (virtualThreads
                ? "virtual threads (concurrency limit " + bizThreads + ")"
                : "fixed pool (" + bizThreads + " threads, bounded queue " + bizQueueCapacity + ")")
                + ", queue timeout " + bizQueueTimeoutMillis + "ms");
        LOG.info("Multipart settings: " + multipartConfig);
        Transport transport = resolveTransport();
        LOG.info("Transport: " + transport.name());

        // One event loop per core: the business pool already owns another set of CPU-bound
        // threads, so doubling the event loops only adds context switches on the same host.
        int workerThreads = Math.max(2, Runtime.getRuntime().availableProcessors());
        EventLoopGroup bossGroup = newEventLoopGroup(1, transport.handlerFactory());
        EventLoopGroup workerGroup = newEventLoopGroup(workerThreads, transport.handlerFactory());
        businessPool = pool;
        boss = bossGroup;
        worker = workerGroup;
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(transport.channelType())
                    .option(ChannelOption.SO_BACKLOG, 1024)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        /**
                         * Initializes the Netty channel pipeline.
                         * @param ch the ch
                         */
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            ch.pipeline()
                                    .addLast(new HttpServerCodec())
                                    .addLast(new HttpObjectAggregator(maxRequestSize))
                                    .addLast(new ChunkedWriteHandler());
                            // Protocol upgrades (WebSocket, ...) install their handlers here so
                            // that non-upgrade HTTP requests still fall through to the MVC handler.
                            for (ChannelPipelineCustomizer customizer : pipelineCustomizers) {
                                customizer.customize(ch.pipeline(), pool);
                            }
                            ch.pipeline()
                                    .addLast(new HttpHandler(routes, pool, interceptors,
                                            multipartConfig, concurrencyLimiter,
                                            serializationConfig, accepting, requestFilters,
                                            argumentValidator, bizQueueTimeoutMillis));
                        }
                    });
            ChannelFuture future = bootstrap.bind(port).syncUninterruptibly();
            serverChannel = future.channel();
            LOG.info("Tenon server started on port " + boundPort());
            if (shutdownHookRegistered.compareAndSet(false, true)) {
                Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "tenon-server-shutdown"));
            }
            return serverChannel;
        } catch (RuntimeException e) {
            stop();
            throw e;
        }
    }

    /**
     * Returns the port the server is actually bound to. Useful when port {@code 0} is requested.
     * @return the bound port, or the configured port when the server is not running
     */
    public int boundPort() {
        if (serverChannel == null) {
            return port;
        }
        InetSocketAddress address = (InetSocketAddress) serverChannel.localAddress();
        return address == null ? port : address.getPort();
    }

    /**
     * Stops the server and releases all Netty and business thread pools.
     */
    public synchronized void stop() {
        // Guard the whole sequence: shutdown hook and start()'s finally may both call stop().
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        // 1. Atomically refuse new requests before touching the pool, so no new task is
        //    submitted while draining. HttpHandler also guards against the submission race.
        accepting.set(false);
        // 2. Stop listening for new connections.
        if (serverChannel != null) {
            serverChannel.close().syncUninterruptibly();
            serverChannel = null;
        }
        // 3. Drain in-flight business tasks while Netty event loops are still alive, so their
        //    writeAndFlush responses can still be delivered. Graceful shutdown first, then a
        //    bounded wait, and only interrupt as a last resort after the timeout.
        ExecutorService pool = businessPool;
        if (pool != null) {
            businessPool = null;
            pool.shutdown();
            try {
                int drainTimeout = shutdownConfig.getDrainTimeoutSeconds();
                if (!pool.awaitTermination(drainTimeout, TimeUnit.SECONDS)) {
                    LOG.warn("Business pool did not drain within " + drainTimeout
                            + "s; forcing shutdownNow()");
                    pool.shutdownNow();
                    int forceTimeout = shutdownConfig.getForceTimeoutSeconds();
                    if (!pool.awaitTermination(forceTimeout, TimeUnit.SECONDS)) {
                        LOG.warn("Business pool still active after shutdownNow()");
                    }
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        // 4. All business tasks are done; now it is safe to tear down the Netty event loops.
        //    A zero quiet period avoids the default ~2s idle wait; the bounded timeout prevents
        //    a stuck channel from blocking shutdown indefinitely.
        long quietPeriod = shutdownConfig.getNettyQuietPeriodSeconds();
        long nettyTimeout = shutdownConfig.getNettyTimeoutSeconds();
        if (boss != null) {
            boss.shutdownGracefully(quietPeriod, nettyTimeout, TimeUnit.SECONDS).syncUninterruptibly();
            boss = null;
        }
        if (worker != null) {
            worker.shutdownGracefully(quietPeriod, nettyTimeout, TimeUnit.SECONDS).syncUninterruptibly();
            worker = null;
        }
        // 5. Close the container last so @PreDestroy callbacks fire after all requests are drained.
        if (contextClosed.compareAndSet(false, true) && appContext != null) {
            appContext.close();
        }
    }
}
