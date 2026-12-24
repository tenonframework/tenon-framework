package org.tenonframework.web.websocket;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateEvent;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.thread.ThreadValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Netty inbound handler that turns WebSocket frames into endpoint callbacks.
 *
 * <p>Installed once per channel by {@link WebSocketPipelineCustomizer}, immediately after the
 * protocol handler. Lifecycle and message callbacks are dispatched to the business executor
 * inside a {@link ThreadValue} scope unless {@code dispatch-to-business-pool} is disabled.</p>
 *
 * @author Tang
 */
public final class WebSocketFrameHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    private static final Log LOG = LogFactory.getLog(WebSocketFrameHandler.class);
    private static final int DEFAULT_CLOSE_STATUS = WebSocketCloseStatus.NORMAL_CLOSURE.code();

    private final WebSocketConfiguration configuration;
    private final WebSocketSessionRegistry registry;
    private final List<WebSocketHandler> handlers;
    private final Executor businessPool;

    private volatile WebSocketSession session;
    private volatile List<WebSocketHandler> endpoints = Collections.emptyList();
    private volatile int closeStatusCode = DEFAULT_CLOSE_STATUS;
    private volatile String closeReason = "";

    /**
     * Creates the frame handler.
     * @param configuration the resolved settings
     * @param registry the shared session registry
     * @param handlers all discovered endpoints
     * @param businessPool executor for endpoint callbacks
     */
    public WebSocketFrameHandler(WebSocketConfiguration configuration,
                                 WebSocketSessionRegistry registry,
                                 List<WebSocketHandler> handlers,
                                 Executor businessPool) {
        this.configuration = configuration == null ? new WebSocketConfiguration() : configuration;
        this.registry = registry == null ? new WebSocketSessionRegistry() : registry;
        this.handlers = handlers == null
                ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(handlers));
        this.businessPool = businessPool == null ? Runnable::run : businessPool;
    }

    /**
     * Handles handshake completion and idle events.
     * @param ctx the channel context
     * @param evt the event
     * @throws Exception when propagation fails
     */
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete) {
            WebSocketServerProtocolHandler.HandshakeComplete complete =
                    (WebSocketServerProtocolHandler.HandshakeComplete) evt;
            WebSocketSession opened = new WebSocketSession(ctx.channel(), complete);
            this.session = opened;
            this.endpoints = endpointsFor(opened);
            registry.register(opened);
            dispatch(() -> notifyOpen(opened));
        } else if (evt instanceof IdleStateEvent && configuration.getIdleTimeoutSeconds() > 0) {
            WebSocketSession current = session;
            if (current != null) {
                LOG.debug("Closing idle WebSocket session " + current.getId());
                current.close(WebSocketCloseStatus.NORMAL_CLOSURE.code(), "idle timeout");
            }
        }
        super.userEventTriggered(ctx, evt);
    }

    /**
     * Converts an inbound frame into a message snapshot and dispatches it to endpoints.
     * @param ctx the channel context
     * @param frame the inbound frame
     */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        WebSocketMessage message = WebSocketMessage.of(frame);
        WebSocketSession current = session;
        if (current == null) {
            return;
        }
        if (message.isClose()) {
            closeStatusCode = message.getStatusCode() < 0 ? DEFAULT_CLOSE_STATUS : message.getStatusCode();
            closeReason = message.getReason() == null ? "" : message.getReason();
            // Netty's automatic close handling is disabled so this frame reaches endpoints;
            // answer it here to complete the closing handshake before shutting the channel down.
            ctx.writeAndFlush(new io.netty.handler.codec.http.websocketx.CloseWebSocketFrame(
                    closeStatusCode, "")).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
        }
        dispatch(() -> notifyMessage(current, message));
    }

    /**
     * Unregisters the session and notifies endpoints when the connection becomes inactive.
     * @param ctx the channel context
     * @throws Exception when propagation fails
     */
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        WebSocketSession closed = session;
        if (closed != null) {
            session = null;
            registry.unregister(closed.getId());
            int status = closeStatusCode;
            String reason = closeReason;
            dispatch(() -> notifyClose(closed, status, reason));
        }
        super.channelInactive(ctx);
    }

    /**
     * Reports channel exceptions to endpoints and closes the connection.
     * @param ctx the channel context
     * @param cause the cause
     * @throws Exception when propagation fails
     */
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        WebSocketSession current = session;
        dispatch(() -> notifyError(current, cause));
        LOG.warn("WebSocket channel error: " + cause.getMessage());
        ctx.close();
    }

    private List<WebSocketHandler> endpointsFor(WebSocketSession opened) {
        List<WebSocketHandler> matched = new ArrayList<>();
        for (WebSocketHandler handler : handlers) {
            if (handler.matches(opened)) {
                matched.add(handler);
            }
        }
        return Collections.unmodifiableList(matched);
    }

    private void dispatch(Runnable task) {
        Runnable scoped = () -> ThreadValue.scope().run(task);
        if (!configuration.isDispatchToBusinessPool()) {
            scoped.run();
            return;
        }
        try {
            businessPool.execute(scoped);
        } catch (RejectedExecutionException e) {
            LOG.warn("Business pool rejected a WebSocket callback; running it on the event loop");
            scoped.run();
        }
    }

    private void notifyOpen(WebSocketSession opened) {
        for (WebSocketHandler handler : endpoints) {
            try {
                handler.onOpen(opened);
            } catch (Exception e) {
                LOG.warn("WebSocket onOpen failed for " + handler.getClass().getName()
                        + ": " + e.getMessage());
                safeError(handler, opened, e);
            }
        }
    }

    private void notifyMessage(WebSocketSession current, WebSocketMessage message) {
        for (WebSocketHandler handler : endpoints) {
            try {
                handler.onMessage(current, message);
            } catch (Exception e) {
                LOG.warn("WebSocket onMessage failed for " + handler.getClass().getName()
                        + ": " + e.getMessage());
                safeError(handler, current, e);
            }
        }
    }

    private void notifyClose(WebSocketSession closed, int status, String reason) {
        for (WebSocketHandler handler : endpoints) {
            try {
                handler.onClose(closed, status, reason);
            } catch (Exception e) {
                LOG.warn("WebSocket onClose failed for " + handler.getClass().getName()
                        + ": " + e.getMessage());
            }
        }
    }

    private void notifyError(WebSocketSession current, Throwable cause) {
        List<WebSocketHandler> targets = endpoints.isEmpty() ? handlers : endpoints;
        for (WebSocketHandler handler : targets) {
            safeError(handler, current, cause);
        }
    }

    private void safeError(WebSocketHandler handler, WebSocketSession current, Throwable cause) {
        try {
            handler.onError(current, cause);
        } catch (Exception ignored) {
            // An endpoint that fails while reporting an error must not break the channel.
        }
    }
}
