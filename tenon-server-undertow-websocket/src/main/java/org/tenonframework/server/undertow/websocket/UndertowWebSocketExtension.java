package org.tenonframework.server.undertow.websocket;

import io.undertow.server.DefaultByteBufferPool;
import io.undertow.server.HttpHandler;
import io.undertow.servlet.Servlets;
import io.undertow.servlet.api.DeploymentManager;
import io.undertow.util.Headers;
import io.undertow.websockets.jsr.WebSocketDeploymentInfo;
import jakarta.servlet.ServletException;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.server.ServerExtension;
import org.tenonframework.server.ServerOptions;
import org.tenonframework.server.undertow.UndertowExtensionHandle;
import org.tenonframework.server.websocket.WebSocketConfig;
import org.tenonframework.server.websocket.WebSocketEndpointRegistry;
import org.tenonframework.server.websocket.WebSocketOriginChecker;
import org.tenonframework.server.websocket.WebSocketSessionRegistry;
import org.xnio.OptionMap;
import org.xnio.Options;
import org.xnio.Xnio;
import org.xnio.XnioWorker;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Optional JSR-356 WebSocket extension for the Undertow provider.
 *
 * <p>Only deployed when {@code web.websocket.enabled} is true and at least one
 * {@code @ServerEndpoint} is present. Upgrade requests are routed to the Undertow WebSocket
 * servlet container before the Tenon MVC dispatcher, so ordinary HTTP throughput is unaffected.</p>
 *
 * @author Tang
 */
public final class UndertowWebSocketExtension implements ServerExtension<UndertowExtensionHandle> {

    private static final Log LOG = LogFactory.getLog(UndertowWebSocketExtension.class);
    private static final long SHUTDOWN_TIMEOUT_MILLIS = 5000L;

    private volatile DeploymentManager deployment;
    private volatile XnioWorker worker;

    @Override
    public String providerName() {
        return "undertow";
    }

    @Override
    public void beforeStart(UndertowExtensionHandle handle, ServerOptions options) {
        WebSocketConfig config = WebSocketConfig.load();
        List<Class<?>> endpoints = WebSocketEndpointRegistry.annotatedEndpoints(
                options.websocketEndpoints());
        if (!config.isEnabled() || endpoints.isEmpty()) {
            return;
        }
        try {
            XnioWorker sharedWorker = Xnio.getInstance().createWorker(OptionMap.builder()
                    .set(Options.WORKER_IO_THREADS, handle.ioThreads())
                    .set(Options.WORKER_TASK_CORE_THREADS, handle.workerThreads())
                    .set(Options.WORKER_TASK_MAX_THREADS, handle.workerThreads())
                    .getMap());
            worker = sharedWorker;
            WebSocketDeploymentInfo wsInfo = new WebSocketDeploymentInfo()
                    .setWorker(() -> sharedWorker)
                    .setBuffers(new DefaultByteBufferPool(true, handle.bufferSize()))
                    .addAnnotatedEndpoints(endpoints)
                    .addListener(config::apply);
            DeploymentManager manager = Servlets.defaultContainer().addDeployment(
                    Servlets.deployment()
                            .setDeploymentName("tenon-server-websocket")
                            .setContextPath("/")
                            .setClassLoader(Thread.currentThread().getContextClassLoader())
                            .addServletContextAttribute(
                                    WebSocketDeploymentInfo.ATTRIBUTE_NAME, wsInfo));
            deployment = manager;
            manager.deploy();
            HttpHandler wsHandler = manager.start();
            HttpHandler httpHandler = handle.httpHandler();
            handle.setRootHandler(exchange -> {
                if (WebSocketEndpointRegistry.isUpgrade(exchange.getRequestPath(),
                        exchange.getRequestHeaders().getFirst(Headers.UPGRADE),
                        exchange.getRequestHeaders().getFirst(Headers.CONNECTION), endpoints)) {
                    if (!WebSocketOriginChecker.isAllowed(
                            exchange.getRequestHeaders().getFirst(Headers.ORIGIN),
                            exchange.getRequestHeaders().getFirst(Headers.HOST),
                            exchange.getRequestScheme(), config.getAllowedOrigins())) {
                        LOG.warn("Rejected WebSocket upgrade from disallowed origin");
                        exchange.setStatusCode(403);
                        exchange.endExchange();
                        return;
                    }
                    wsHandler.handleRequest(exchange);
                } else {
                    httpHandler.handleRequest(exchange);
                }
            });
            handle.setWorker(sharedWorker);
            LOG.info("WebSocket settings: " + config + ", endpoints=" + endpoints.size());
        } catch (IOException | ServletException e) {
            throw new IllegalStateException("Failed to start Undertow WebSocket deployment", e);
        }
    }

    @Override
    public void beforeStop(UndertowExtensionHandle handle, ServerOptions options) {
        WebSocketSessionRegistry.global().closeAll(1001, "server shutdown");
    }

    @Override
    public void afterStop(UndertowExtensionHandle handle, ServerOptions options) {
        DeploymentManager manager = deployment;
        deployment = null;
        if (manager != null) {
            manager.undeploy();
        }
        XnioWorker sharedWorker = worker;
        worker = null;
        if (sharedWorker != null) {
            sharedWorker.shutdown();
            try {
                sharedWorker.awaitTermination(SHUTDOWN_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
