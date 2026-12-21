package org.tenonframework.web.codec;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import io.netty.util.ReferenceCountUtil;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.ArgumentResolver;
import org.tenonframework.web.adapt.RequestContext;
import org.tenonframework.web.adapt.ResponseWriter;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.context.DefaultContext;
import org.tenonframework.web.context.DefaultRequest;
import org.tenonframework.web.context.DefaultResponse;
import org.tenonframework.web.context.WebContextHolder;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.intercept.InterceptorChain;
import org.tenonframework.web.multipart.MultipartException;
import org.tenonframework.web.route.RouteMatch;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.ioc.scope.RequestScopeContext;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;

/**
 * Netty inbound handler that routes requests and dispatches business logic to an isolated thread pool.
 *
 * @author Tang
 */
public final class HttpHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final Log LOG = LogFactory.getLog(HttpHandler.class);

    private final RouteTrie routes;
    private final ArgumentResolver argumentResolver = new ArgumentResolver();
    private final ExecutorService businessPool;
    private final List<Interceptor> interceptors;
    private final MultipartConfig multipartConfig;
    private final Semaphore concurrencyLimiter;

    /**
     * Creates a new HttpHandler without interceptors and with default multipart settings.
     * @param routes the routes
     * @param businessPool the businessPool
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool) {
        this(routes, businessPool, Collections.emptyList(), new MultipartConfig());
    }

    /**
     * Creates a new HttpHandler with default multipart settings.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors) {
        this(routes, businessPool, interceptors, new MultipartConfig());
    }

    /**
     * Creates a new HttpHandler.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig) {
        this(routes, businessPool, interceptors, multipartConfig, null);
    }

    /**
     * Creates a new HttpHandler.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter) {
        super(false);
        this.routes = routes;
        this.businessPool = businessPool;
        this.interceptors = interceptors == null ? Collections.emptyList() : interceptors;
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
        this.concurrencyLimiter = concurrencyLimiter;
    }

    /**
     * Handles an inbound HTTP request on the Netty event loop.
     *
     * <p>The Netty request is released explicitly because business logic runs on a separate
     * thread pool and multipart parsing may happen there.</p>
     *
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest nettyRequest) {
        RequestContext request = null;
        try {
            if (!multipartConfig.isEnabled() && HttpPostRequestDecoder.isMultipart(nettyRequest)) {
                MultipartException error = new MultipartException(400, "Multipart uploads are disabled");
                ResponseWriter.writeError(ctx, nettyRequest, HttpResponseStatus.BAD_REQUEST,
                        error, Collections.emptyMap());
                ReferenceCountUtil.release(nettyRequest);
                return;
            }
            String remoteAddress = ctx.channel().remoteAddress() == null
                    ? null : ctx.channel().remoteAddress().toString();
            request = new RequestContext(nettyRequest, remoteAddress, multipartConfig);
            RouteMatch match = routes.match(request.getMethod(), request.getPath());
            if (match == null) {
                ResponseWriter.writeJson(ctx, nettyRequest, HttpResponseStatus.NOT_FOUND,
                        Collections.singletonMap("error", "not found"));
                request.cleanup();
                ReferenceCountUtil.release(nettyRequest);
                return;
            }
            // Dispatch business logic to an isolated pool so slow code never blocks the event loop.
            RequestContext activeRequest = request;
            dispatch(ctx, nettyRequest, activeRequest, match);
        } catch (Throwable t) {
            LOG.error("Request handling failed before dispatch: " + nettyRequest.uri(), t);
            HttpResponseStatus status = t instanceof MultipartException
                    ? HttpResponseStatus.valueOf(((MultipartException) t).status())
                    : HttpResponseStatus.INTERNAL_SERVER_ERROR;
            ResponseWriter.writeError(ctx, nettyRequest, status, t, Collections.emptyMap());
            if (request != null) {
                request.cleanup();
            }
            ReferenceCountUtil.release(nettyRequest);
        }
    }

    /**
     * Dispatches a request to the business executor, enforcing the optional concurrency limit.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param match the match
     */
    private void dispatch(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                          RequestContext request, RouteMatch match) {
        if (concurrencyLimiter == null) {
            businessPool.execute(() -> handleBusiness(ctx, nettyRequest, request, match));
            return;
        }
        try {
            concurrencyLimiter.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ResponseWriter.writeError(ctx, nettyRequest, HttpResponseStatus.SERVICE_UNAVAILABLE,
                    e, Collections.emptyMap());
            request.cleanup();
            ReferenceCountUtil.release(nettyRequest);
            return;
        }
        try {
            businessPool.execute(() -> {
                try {
                    handleBusiness(ctx, nettyRequest, request, match);
                } finally {
                    concurrencyLimiter.release();
                }
            });
        } catch (Throwable t) {
            concurrencyLimiter.release();
            throw t;
        }
    }

    /**
     * Executes controller logic on the isolated business thread pool.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param match the match
     */
    private void handleBusiness(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                                RequestContext request, RouteMatch match) {
        RequestScopeContext.begin(); // Start the request scope.
        Response webResponse = new DefaultResponse();
        try {
            Request webRequest = new DefaultRequest(request, match.getPathParams());
            Context context = new DefaultContext(webRequest, webResponse);
            WebContextHolder.set(context);

            InterceptorChain chain = new InterceptorChain(interceptors, context, match.getRoute());
            Object result = null;
            Throwable failure = null;
            try {
                if (chain.beforeHandle()) {
                    Method method = match.getRoute().getMethod();
                    Object controller = match.getRoute().getController();
                    Object[] args = argumentResolver.resolve(method, request, match.getPathParams());
                    result = method.invoke(controller, args);
                    chain.afterHandle(result);
                }
            } catch (Throwable t) {
                failure = t;
                throw t;
            } finally {
                chain.finalProcess(failure);
            }

            Object body = webResponse.hasBody() ? webResponse.body() : result;
            HttpResponseStatus status = HttpResponseStatus.valueOf(webResponse.status());
            ResponseWriter.writeJson(ctx, nettyRequest, status, body, webResponse.headers());
        } catch (Throwable t) {
            LOG.error("Request handling failed: " + request.getMethod() + " " + request.getPath(), t);
            HttpResponseStatus status = t instanceof MultipartException
                    ? HttpResponseStatus.valueOf(((MultipartException) t).status())
                    : HttpResponseStatus.INTERNAL_SERVER_ERROR;
            ResponseWriter.writeError(ctx, nettyRequest, status, t, webResponse.headers());
        } finally {
            WebContextHolder.clear(); // Remove the thread-local context to prevent leaks.
            RequestScopeContext.end(); // End the request scope to prevent ThreadLocal leaks.
            request.cleanup(); // Remove temporary files created by multipart parsing.
            ReferenceCountUtil.release(nettyRequest); // Balance the retained aggregated request.
        }
    }
}
