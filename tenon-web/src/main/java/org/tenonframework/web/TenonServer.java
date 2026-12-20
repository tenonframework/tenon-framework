package org.tenonframework.web;

import io.netty.bootstrap.ServerBootstrap;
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

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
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
    private final MultipartConfig multipartConfig;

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
        this.port = port;
        this.appContext = appContext;
        this.bizThreads = bizThreads;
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
     * Starts the HTTP server and blocks until the channel group closes.
     * @throws InterruptedException if the operation fails
     */
    public void start() throws InterruptedException {
        RouteTrie routes = new ResourceScanner(appContext).buildRoutes();
        List<Interceptor> interceptors = appContext.getBeansOfType(Interceptor.class);
        interceptors.sort(Comparator.comparingInt(Interceptor::order));
        ExecutorService businessPool = Executors.newFixedThreadPool(bizThreads, namedFactory());
        int maxRequestSize = (int) Math.min(multipartConfig.getMaxRequestSize(), Integer.MAX_VALUE);
        LOG.info("Multipart settings: " + multipartConfig);

        EventLoopGroup boss = new NioEventLoopGroup(1);
        EventLoopGroup worker = new NioEventLoopGroup();
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(boss, worker)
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
                                    .addLast(new HttpHandler(routes, businessPool, interceptors,
                                            multipartConfig));
                        }
                    });
            bootstrap.bind(port).sync();
            LOG.info("Tenon server started on port " + port);
        } finally {
            // Shutdown hook releases the thread pools when the JVM exits.
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                businessPool.shutdown();
                boss.shutdownGracefully();
                worker.shutdownGracefully();
            }));
        }
    }
}
