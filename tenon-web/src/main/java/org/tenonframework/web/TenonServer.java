package org.tenonframework.web;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.codec.HttpHandler;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.route.ResourceScanner;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.context.AppContext;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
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
    private final AppContext appContext;
    private final int bizThreads;
    private final boolean virtualThreads;
    private final MultipartConfig multipartConfig;

    private final AtomicBoolean shutdownHookRegistered = new AtomicBoolean();
    private volatile Channel serverChannel;
    private volatile EventLoopGroup boss;
    private volatile EventLoopGroup worker;
    private volatile ExecutorService businessPool;

    /**
     * Creates a new TenonServer with default multipart settings.
     * @param port the port
     * @param appContext the appContext
     */
    public TenonServer(int port, AppContext appContext) {
        this(port, appContext, Runtime.getRuntime().availableProcessors() * 2,
                new MultipartConfig());
    }

    /**
     * Creates a new TenonServer with default multipart settings.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads the bizThreads
     */
    public TenonServer(int port, AppContext appContext, int bizThreads) {
        this(port, appContext, bizThreads, new MultipartConfig());
    }

    /**
     * Creates a new TenonServer.
     * @param port the port
     * @param appContext the appContext
     * @param multipartConfig the multipart upload configuration
     */
    public TenonServer(int port, AppContext appContext, MultipartConfig multipartConfig) {
        this(port, appContext, Runtime.getRuntime().availableProcessors() * 2, multipartConfig);
    }

    /**
     * Creates a new TenonServer.
     * @param port the port
     * @param appContext the appContext
     * @param bizThreads the bizThreads
     * @param multipartConfig the multipart upload configuration
     */
    public TenonServer(int port, AppContext appContext, int bizThreads,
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
    public TenonServer(int port, AppContext appContext, int bizThreads,
                       MultipartConfig multipartConfig, boolean virtualThreads) {
        this.port = port;
        this.appContext = appContext;
        this.bizThreads = Math.max(1, bizThreads);
        this.virtualThreads = virtualThreads;
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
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
            return Executors.newFixedThreadPool(bizThreads, namedFactory());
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
        ExecutorService pool = createBusinessPool();
        Semaphore concurrencyLimiter = virtualThreads ? new Semaphore(bizThreads, true) : null;
        int maxRequestSize = (int) Math.min(multipartConfig.getMaxRequestSize(), Integer.MAX_VALUE);
        LOG.info("Business executor: " + (virtualThreads
                ? "virtual threads (concurrency limit " + bizThreads + ")"
                : "fixed pool (" + bizThreads + " threads)"));
        LOG.info("Multipart settings: " + multipartConfig);

        EventLoopGroup bossGroup = new NioEventLoopGroup(1);
        EventLoopGroup workerGroup = new NioEventLoopGroup();
        businessPool = pool;
        boss = bossGroup;
        worker = workerGroup;
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1024)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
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
                                    .addLast(new HttpHandler(routes, pool, interceptors,
                                            multipartConfig, concurrencyLimiter));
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
        if (serverChannel != null) {
            serverChannel.close().syncUninterruptibly();
            serverChannel = null;
        }
        if (businessPool != null) {
            businessPool.shutdownNow();
            businessPool = null;
        }
        if (boss != null) {
            boss.shutdownGracefully().syncUninterruptibly();
            boss = null;
        }
        if (worker != null) {
            worker.shutdownGracefully().syncUninterruptibly();
            worker = null;
        }
    }
}
