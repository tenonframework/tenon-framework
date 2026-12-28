package org.tenonframework.server.undertow;

import io.undertow.Undertow;
import io.undertow.UndertowOptions;
import io.undertow.server.handlers.BlockingHandler;
import io.undertow.server.handlers.GracefulShutdownHandler;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.AbstractServer;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.config.UndertowConfig;

import java.net.InetSocketAddress;

/**
 * Undertow provider for the Tenon server SPI.
 *
 * <p>Uses {@code BlockingHandler} so requests execute directly on XNIO worker threads.
 * {@code GracefulShutdownHandler} stops admitting new requests and lets in-flight exchanges
 * finish their responses before the container is closed.</p>
 *
 * @author Tang
 */
public final class UndertowServer extends AbstractServer {

    private static final Log LOG = LogFactory.getLog(UndertowServer.class);
    private static final long SHUTDOWN_TIMEOUT_MILLIS = 5000L;

    private volatile Undertow undertow;
    private volatile GracefulShutdownHandler graceful;

    /**
     * Creates an Undertow server from resolved provider options.
     * @param options the server options
     */
    public UndertowServer(ServerOptions options) {
        super(options);
    }

    @Override
    public String name() {
        return "undertow";
    }

    @Override
    public int boundPort() {
        Undertow running = undertow;
        if (running != null && !running.getListenerInfo().isEmpty()) {
            java.net.SocketAddress address = running.getListenerInfo().get(0).getAddress();
            if (address instanceof InetSocketAddress inet) {
                return inet.getPort();
            }
        }
        return options.port();
    }

    @Override
    protected void doStart() {
        UndertowConfig config = serverConfig.getUndertow();
        int ioThreads = config.getIoThreads() > 0
                ? config.getIoThreads() : Math.max(2, Runtime.getRuntime().availableProcessors());
        int workers = config.getWorkerThreads() > 0
                ? config.getWorkerThreads() : UndertowConfig.defaultWorkerThreads();
        int bufferSize = config.getBufferSize() > 0
                ? config.getBufferSize() : UndertowConfig.DEFAULT_BUFFER_SIZE;
        LOG.info("Undertow settings: ioThreads=" + ioThreads + ", workerThreads=" + workers
                + ", bufferSize=" + bufferSize);
        int maxRequestSize = (int) Math.min(multipartConfig.getMaxRequestSize(), Integer.MAX_VALUE);
        GracefulShutdownHandler shutdownHandler = new GracefulShutdownHandler(
                new BlockingHandler(exchange ->
                        dispatcher.handle(new UndertowExchange(exchange, maxRequestSize))));
        shutdownHandler.start();
        graceful = shutdownHandler;
        undertow = Undertow.builder()
                .addHttpListener(options.port(), "0.0.0.0")
                .setIoThreads(ioThreads)
                .setWorkerThreads(workers)
                .setBufferSize(bufferSize)
                .setServerOption(UndertowOptions.MAX_ENTITY_SIZE, (long) maxRequestSize)
                .setServerOption(UndertowOptions.SHUTDOWN_TIMEOUT, (int) SHUTDOWN_TIMEOUT_MILLIS)
                .setHandler(shutdownHandler)
                .build();
        undertow.start();
    }

    @Override
    protected void doStop() {
        GracefulShutdownHandler handler = graceful;
        if (handler != null) {
            graceful = null;
            handler.shutdown();
            try {
                handler.awaitShutdown(SHUTDOWN_TIMEOUT_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        Undertow running = undertow;
        if (running != null) {
            undertow = null;
            running.stop();
        }
    }
}
