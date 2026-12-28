package org.tenonframework.server.undertow;

import io.undertow.Undertow;
import io.undertow.UndertowOptions;
import io.undertow.server.HttpHandler;
import io.undertow.server.handlers.BlockingHandler;
import io.undertow.server.handlers.GracefulShutdownHandler;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.AbstractServer;
import org.tenonframework.server.ServerExtension;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.config.UndertowConfig;
import org.xnio.XnioWorker;

import java.net.InetSocketAddress;
import java.util.List;

/**
 * Undertow provider for the Tenon server SPI.
 *
 * <p>Uses {@code BlockingHandler} so requests execute directly on XNIO worker threads.
 * {@code GracefulShutdownHandler} stops admitting new requests and lets in-flight exchanges
 * finish their responses before the container is closed. Optional features such as WebSocket
 * are attached through {@link ServerExtension} instances discovered on the classpath.</p>
 *
 * @author Tang
 */
public final class UndertowServer extends AbstractServer {

    private static final Log LOG = LogFactory.getLog(UndertowServer.class);
    private static final long SHUTDOWN_TIMEOUT_MILLIS = 5000L;

    private volatile Undertow undertow;
    private volatile GracefulShutdownHandler graceful;
    private volatile ExtensionHandle extensionHandle;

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
        HttpHandler httpHandler = new BlockingHandler(exchange ->
                dispatcher.handle(new UndertowExchange(exchange, maxRequestSize)));
        Undertow.Builder builder = Undertow.builder()
                .addHttpListener(options.port(), "0.0.0.0")
                .setIoThreads(ioThreads)
                .setWorkerThreads(workers)
                .setBufferSize(bufferSize)
                .setServerOption(UndertowOptions.MAX_ENTITY_SIZE, (long) maxRequestSize)
                .setServerOption(UndertowOptions.SHUTDOWN_TIMEOUT, (int) SHUTDOWN_TIMEOUT_MILLIS);
        ExtensionHandle handle = new ExtensionHandle(
                builder, httpHandler, ioThreads, workers, bufferSize, maxRequestSize, options);
        extensionHandle = handle;

        List<ServerExtension<UndertowExtensionHandle>> active = extensions();
        for (ServerExtension<UndertowExtensionHandle> extension : active) {
            extension.beforeStart(handle, options);
        }
        GracefulShutdownHandler shutdownHandler = new GracefulShutdownHandler(handle.rootHandler());
        shutdownHandler.start();
        graceful = shutdownHandler;
        builder.setHandler(shutdownHandler);
        undertow = builder.build();
        undertow.start();
        for (ServerExtension<UndertowExtensionHandle> extension : active) {
            extension.afterStart(handle, options);
        }
    }

    @Override
    protected void doStop() {
        ExtensionHandle handle = extensionHandle;
        extensionHandle = null;
        List<ServerExtension<UndertowExtensionHandle>> active = extensions();
        if (handle != null) {
            for (ServerExtension<UndertowExtensionHandle> extension : active) {
                extension.beforeStop(handle, options);
            }
        }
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
        if (handle != null) {
            for (ServerExtension<UndertowExtensionHandle> extension : active) {
                extension.afterStop(handle, options);
            }
        }
    }

    private static final class ExtensionHandle implements UndertowExtensionHandle {

        private final Undertow.Builder builder;
        private final HttpHandler httpHandler;
        private final int ioThreads;
        private final int workerThreads;
        private final int bufferSize;
        private final int maxRequestSize;
        private final ServerOptions options;
        private volatile HttpHandler rootHandler;

        private ExtensionHandle(Undertow.Builder builder, HttpHandler httpHandler,
                                int ioThreads, int workerThreads, int bufferSize,
                                int maxRequestSize, ServerOptions options) {
            this.builder = builder;
            this.httpHandler = httpHandler;
            this.rootHandler = httpHandler;
            this.ioThreads = ioThreads;
            this.workerThreads = workerThreads;
            this.bufferSize = bufferSize;
            this.maxRequestSize = maxRequestSize;
            this.options = options;
        }

        private HttpHandler rootHandler() {
            return rootHandler;
        }

        @Override
        public Undertow.Builder builder() {
            return builder;
        }

        @Override
        public HttpHandler httpHandler() {
            return httpHandler;
        }

        @Override
        public void setRootHandler(HttpHandler handler) {
            this.rootHandler = handler == null ? httpHandler : handler;
        }

        @Override
        public void setWorker(XnioWorker worker) {
            builder.setWorker(worker);
        }

        @Override
        public int ioThreads() {
            return ioThreads;
        }

        @Override
        public int workerThreads() {
            return workerThreads;
        }

        @Override
        public int bufferSize() {
            return bufferSize;
        }

        @Override
        public int maxRequestSize() {
            return maxRequestSize;
        }

        @Override
        public ServerOptions options() {
            return options;
        }
    }
}
