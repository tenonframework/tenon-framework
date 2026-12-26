package org.tenonframework.web.codec;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import io.netty.util.ReferenceCountUtil;
import io.netty.util.concurrent.ScheduledFuture;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.ArgumentResolver;
import org.tenonframework.web.adapt.CompiledRoute;
import org.tenonframework.web.adapt.RequestContext;
import org.tenonframework.web.adapt.ResponseWriter;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.SerializationConfig;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.context.DefaultContext;
import org.tenonframework.web.context.DefaultRequest;
import org.tenonframework.web.context.DefaultResponse;
import org.tenonframework.web.context.WebContextHolder;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.intercept.InterceptorChain;
import org.tenonframework.web.multipart.MultipartException;
import org.tenonframework.web.validation.ArgumentValidator;
import org.tenonframework.web.validation.ValidationException;
import org.tenonframework.web.route.Route;
import org.tenonframework.web.route.RouteMatch;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.ioc.scope.RequestScopeContext;
import org.tenonframework.core.thread.ThreadValue;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Netty inbound handler that routes requests and dispatches business logic to an isolated thread pool.
 *
 * @author Tang
 */
public final class HttpHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final Log LOG = LogFactory.getLog(HttpHandler.class);

    private final RouteTrie routes;
    private final ObjectMapper serializationMapper;
    private final ArgumentResolver argumentResolver;
    private final ExecutorService businessPool;
    private final List<Interceptor> interceptors;
    private final Map<Route, CompiledRoute> compiledRoutes;
    private final List<RequestFilter> requestFilters;
    private final ArgumentValidator argumentValidator;
    private final MultipartConfig multipartConfig;
    private final Semaphore concurrencyLimiter;
    /** Maximum time a task may wait in the business queue before failing fast; 0 disables it. */
    private final long queueTimeoutMillis;
    /** Shared flag owned by the server; once false, new requests are refused during shutdown. */
    private final AtomicBoolean accepting;

    /**
     * Creates a new HttpHandler without interceptors and with default multipart settings.
     * @param routes the routes
     * @param businessPool the businessPool
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool) {
        this(routes, businessPool, Collections.emptyList(), new MultipartConfig(), null,
                new SerializationConfig());
    }

    /**
     * Creates a new HttpHandler with default multipart settings.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors) {
        this(routes, businessPool, interceptors, new MultipartConfig(), null,
                new SerializationConfig());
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
        this(routes, businessPool, interceptors, multipartConfig, null, new SerializationConfig());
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
        this(routes, businessPool, interceptors, multipartConfig, concurrencyLimiter,
                new SerializationConfig());
    }

    /**
     * Creates a new HttpHandler with explicit serialization settings.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     * @param serializationConfig the JSON serialization configuration
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter,
                       SerializationConfig serializationConfig) {
        this(routes, businessPool, interceptors, multipartConfig, concurrencyLimiter,
                serializationConfig, new AtomicBoolean(true));
    }

    /**
     * Creates a new HttpHandler with a shared shutdown flag. When {@code accepting} turns false,
     * the handler refuses to dispatch new requests to the business pool, which lets the server
     * drain in-flight tasks without new work arriving.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param accepting shared flag that is flipped to false during graceful shutdown
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter,
                       SerializationConfig serializationConfig, AtomicBoolean accepting) {
        this(routes, businessPool, interceptors, multipartConfig, concurrencyLimiter,
                serializationConfig, accepting, Collections.emptyList());
    }

    /**
     * Creates a new HttpHandler with request filters that run before route matching.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param accepting shared flag that is flipped to false during graceful shutdown
     * @param requestFilters filters applied before routing, for example CORS preflight handling
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter,
                       SerializationConfig serializationConfig, AtomicBoolean accepting,
                       List<RequestFilter> requestFilters) {
        this(routes, businessPool, interceptors, multipartConfig, concurrencyLimiter,
                serializationConfig, accepting, requestFilters, null);
    }

    /**
     * Creates a new HttpHandler with request filters and an optional argument validator.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param accepting shared flag that is flipped to false during graceful shutdown
     * @param requestFilters filters applied before routing, for example CORS preflight handling
     * @param argumentValidator optional validator applied to resolved controller arguments
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter,
                       SerializationConfig serializationConfig, AtomicBoolean accepting,
                       List<RequestFilter> requestFilters, ArgumentValidator argumentValidator) {
        this(routes, businessPool, interceptors, multipartConfig, concurrencyLimiter,
                serializationConfig, accepting, requestFilters, argumentValidator, 0L);
    }

    /**
     * Creates a new HttpHandler with request filters, argument validation and a queue wait timeout.
     * @param routes the routes
     * @param businessPool the businessPool
     * @param interceptors the interceptors
     * @param multipartConfig the multipart upload configuration
     * @param concurrencyLimiter optional limiter used with virtual threads
     * @param serializationConfig the JSON serialization configuration
     * @param accepting shared flag that is flipped to false during graceful shutdown
     * @param requestFilters filters applied before routing, for example CORS preflight handling
     * @param argumentValidator optional validator applied to resolved controller arguments
     * @param queueTimeoutMillis maximum queue wait before returning 503; {@code 0} disables it
     */
    public HttpHandler(RouteTrie routes, ExecutorService businessPool, List<Interceptor> interceptors,
                       MultipartConfig multipartConfig, Semaphore concurrencyLimiter,
                       SerializationConfig serializationConfig, AtomicBoolean accepting,
                       List<RequestFilter> requestFilters, ArgumentValidator argumentValidator,
                       long queueTimeoutMillis) {
        super(false);
        this.routes = routes;
        this.businessPool = businessPool;
        this.interceptors = interceptors == null ? Collections.emptyList() : interceptors;
        this.requestFilters = requestFilters == null ? Collections.emptyList() : requestFilters;
        this.argumentValidator = argumentValidator;
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
        this.concurrencyLimiter = concurrencyLimiter;
        this.queueTimeoutMillis = Math.max(0L, queueTimeoutMillis);
        this.accepting = accepting == null ? new AtomicBoolean(true) : accepting;
        this.serializationMapper = JacksonObjectMapperFactory.create(serializationConfig);
        this.argumentResolver = new ArgumentResolver(this.serializationMapper, argumentValidator);
        Interceptor[] staticInterceptors = InterceptorChain.compileStatic(this.interceptors);
        Interceptor[] dynamicInterceptors = InterceptorChain.compileDynamic(this.interceptors);
        Map<Route, CompiledRoute> compiled = new IdentityHashMap<>();
        for (Route route : routes.allRoutes()) {
            compiled.put(route, new CompiledRoute(route, argumentResolver, argumentValidator,
                    staticInterceptors, dynamicInterceptors));
        }
        this.compiledRoutes = compiled;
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
            if (!accepting.get()) {
                ResponseWriter.writeJson(serializationMapper, ctx, nettyRequest,
                        HttpResponseStatus.SERVICE_UNAVAILABLE,
                        Collections.singletonMap("error", "server is shutting down"),
                        Collections.emptyMap());
                ReferenceCountUtil.release(nettyRequest);
                return;
            }
            if (!multipartConfig.isEnabled() && HttpPostRequestDecoder.isMultipart(nettyRequest)) {
                MultipartException error = new MultipartException(400, "Multipart uploads are disabled");
                ResponseWriter.writeError(serializationMapper, ctx, nettyRequest, HttpResponseStatus.BAD_REQUEST,
                        error, Collections.emptyMap());
                ReferenceCountUtil.release(nettyRequest);
                return;
            }
            String remoteAddress = ctx.channel().remoteAddress() == null
                    ? null : ctx.channel().remoteAddress().toString();
            request = new RequestContext(nettyRequest, remoteAddress, multipartConfig);

            // Filters need a mutable Response/Context to short-circuit with headers. When no
            // filters are registered (the common case), skip those three objects on the event
            // loop and carry an empty header map into the business response.
            Response webResponse = null;
            Map<String, String> filterHeaders = Collections.emptyMap();
            if (!requestFilters.isEmpty()) {
                webResponse = new DefaultResponse();
                Request webRequest = new DefaultRequest(request, Collections.emptyMap());
                Context filterContext = new DefaultContext(webRequest, webResponse);
                for (RequestFilter filter : requestFilters) {
                    if (!filter.matches(webRequest)) {
                        continue;
                    }
                    if (!filter.filter(filterContext)) {
                        HttpResponseStatus status = HttpResponseStatus.valueOf(webResponse.status());
                        if (webResponse.hasBody()) {
                            ResponseWriter.writeBody(serializationMapper, ctx, nettyRequest, status,
                                    webResponse.body(), webResponse.headers());
                        } else {
                            ResponseWriter.writeEmpty(ctx, nettyRequest, status, webResponse.headers());
                        }
                        request.cleanup();
                        ReferenceCountUtil.release(nettyRequest);
                        return;
                    }
                }
                if (!webResponse.headers().isEmpty()) {
                    filterHeaders = new LinkedHashMap<>(webResponse.headers());
                }
            }

            RouteMatch match = routes.match(request.getMethod(), request.getPath());
            if (match == null && "HEAD".equalsIgnoreCase(request.getMethod())) {
                // HEAD has no route annotation of its own; serve it through the GET route.
                match = routes.match("GET", request.getPath());
            }
            if (match == null) {
                ResponseWriter.writeJson(serializationMapper, ctx, nettyRequest,
                        HttpResponseStatus.NOT_FOUND,
                        Collections.singletonMap("error", "not found"),
                        webResponse == null ? filterHeaders : webResponse.headers());
                request.cleanup();
                ReferenceCountUtil.release(nettyRequest);
                return;
            }
            // Dispatch business logic to an isolated pool so slow code never blocks the event loop.
            // Carry headers set by filters (e.g. CORS) into the eventual business response.
            dispatch(ctx, nettyRequest, request, match, filterHeaders);
        } catch (Throwable t) {
            LOG.error("Request handling failed before dispatch: " + nettyRequest.uri(), t);
            HttpResponseStatus status = t instanceof MultipartException
                    ? HttpResponseStatus.valueOf(((MultipartException) t).status())
                    : HttpResponseStatus.INTERNAL_SERVER_ERROR;
            ResponseWriter.writeError(serializationMapper, ctx, nettyRequest, status, t,
                    Collections.emptyMap());
            if (request != null) {
                request.cleanup();
            }
            ReferenceCountUtil.release(nettyRequest);
        }
    }

    /**
     * Dispatches a request to the bounded business executor, failing fast with 503 when the
     * server is shutting down, the queue is full or the concurrency limit is reached.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param match the match
     * @param filterHeaders headers collected by request filters, carried into the business response
     */
    private void dispatch(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                          RequestContext request, RouteMatch match, Map<String, String> filterHeaders) {
        if (concurrencyLimiter == null) {
            BusinessTask task = new BusinessTask(ctx, nettyRequest, request, match, filterHeaders);
            try {
                businessPool.execute(task);
            } catch (RejectedExecutionException e) {
                rejectRequest(ctx, nettyRequest, request, filterHeaders);
                return;
            }
            // QueueTimeoutExecutor enforces the deadline itself with zero per-request timers;
            // keep the event-loop timer only for callers supplying a plain ThreadPoolExecutor.
            if (queueTimeoutMillis > 0 && !(businessPool instanceof QueueTimeoutExecutor)) {
                scheduleQueueExpiration(ctx, nettyRequest, request, filterHeaders, task);
            }
            return;
        }
        // Non-blocking acquisition avoids parking a Netty event loop thread under overload.
        if (!concurrencyLimiter.tryAcquire()) {
            rejectRequest(ctx, nettyRequest, request, filterHeaders);
            return;
        }
        try {
            businessPool.execute(() -> {
                try {
                    executeBusiness(ctx, nettyRequest, request, match, filterHeaders);
                } finally {
                    concurrencyLimiter.release();
                }
            });
        } catch (RejectedExecutionException e) {
            concurrencyLimiter.release();
            rejectRequest(ctx, nettyRequest, request, filterHeaders);
        } catch (Throwable t) {
            concurrencyLimiter.release();
            throw t;
        }
    }

    /**
     * Schedules a queue-wait deadline on the channel's event loop. If the task is still waiting
     * in the bounded queue when the deadline fires, it is removed and answered with 503. The
     * timer is cancelled when the task starts, so completed requests leave no timers behind.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param filterHeaders headers collected by request filters
     * @param task the queued business task
     */
    private void scheduleQueueExpiration(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                                         RequestContext request, Map<String, String> filterHeaders,
                                         BusinessTask task) {
        if (queueTimeoutMillis <= 0) {
            return;
        }
        ScheduledFuture<?> timeout = ctx.executor().schedule(() -> {
            if (businessPool instanceof ThreadPoolExecutor pool && pool.remove(task)) {
                task.onQueueTimeout();
            }
        }, queueTimeoutMillis, TimeUnit.MILLISECONDS);
        task.attachTimeout(timeout);
    }

    /**
     * Executes controller logic on the isolated business thread pool, skipping requests whose
     * client has already disconnected so no ghost work is performed.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param match the match
     * @param filterHeaders headers collected by request filters, merged into the response
     */
    private void executeBusiness(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                                 RequestContext request, RouteMatch match,
                                 Map<String, String> filterHeaders) {
        if (!ctx.channel().isActive()) {
            request.cleanup();
            ReferenceCountUtil.release(nettyRequest);
            return;
        }
        // A structured scope keeps ThreadValue bindings (web context, request
        // scope, transactions) confined to this request on Java 25 and later.
        ThreadValue.runInScope(
                () -> handleBusiness(ctx, nettyRequest, request, match, filterHeaders));
    }

    /**
     * A queued business task that owns its queue-wait expiration handle.
     */
    private final class BusinessTask implements QueueTimeoutExecutor.TimedTask {

        private final ChannelHandlerContext ctx;
        private final FullHttpRequest nettyRequest;
        private final RequestContext request;
        private final RouteMatch match;
        private final Map<String, String> filterHeaders;
        private volatile ScheduledFuture<?> timeout;
        private volatile boolean started;
        private volatile long enqueueNanos;
        private final AtomicBoolean expired = new AtomicBoolean();

        private BusinessTask(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                             RequestContext request, RouteMatch match,
                             Map<String, String> filterHeaders) {
            this.ctx = ctx;
            this.nettyRequest = nettyRequest;
            this.request = request;
            this.match = match;
            this.filterHeaders = filterHeaders;
        }

        private void attachTimeout(ScheduledFuture<?> timeout) {
            this.timeout = timeout;
            if (started && timeout != null) {
                timeout.cancel(false);
            }
        }

        @Override
        public void run() {
            started = true;
            ScheduledFuture<?> pending = timeout;
            if (pending != null) {
                pending.cancel(false);
            }
            if (!isExpired()) {
                executeBusiness(ctx, nettyRequest, request, match, filterHeaders);
            }
        }

        @Override
        public void onQueueTimeout() {
            writeServiceUnavailable(ctx, nettyRequest, request, filterHeaders,
                    "request queue timeout", true);
        }

        @Override
        public void markEnqueued(long nanos) {
            this.enqueueNanos = nanos;
        }

        @Override
        public long enqueueNanos() {
            return enqueueNanos;
        }

        @Override
        public boolean claimExpired() {
            return expired.compareAndSet(false, true);
        }

        @Override
        public boolean isExpired() {
            return expired.get();
        }
    }

    /**
     * Responds with 503 when the request cannot be admitted, releasing all request-scoped
     * resources. This also closes the race between the accepting check and task submission
     * during graceful shutdown.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param headers headers collected by request filters
     */
    private void rejectRequest(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                               RequestContext request, Map<String, String> headers) {
        boolean shuttingDown = !accepting.get();
        writeServiceUnavailable(ctx, nettyRequest, request, headers,
                shuttingDown ? "server is shutting down" : "server overloaded", !shuttingDown);
    }

    /**
     * Writes a 503 JSON response with an optional Retry-After header and releases the request.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param headers headers collected by request filters
     * @param message error message returned in the JSON body
     * @param retry whether to add a Retry-After hint
     */
    private void writeServiceUnavailable(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                                         RequestContext request, Map<String, String> headers,
                                         String message, boolean retry) {
        Map<String, String> responseHeaders = new LinkedHashMap<>(headers);
        if (retry) {
            responseHeaders.put("Retry-After", "1");
        }
        ResponseWriter.writeJson(serializationMapper, ctx, nettyRequest,
                HttpResponseStatus.SERVICE_UNAVAILABLE,
                Collections.singletonMap("error", message), responseHeaders);
        request.cleanup();
        ReferenceCountUtil.release(nettyRequest);
    }

    /**
     * Executes controller logic on the isolated business thread pool.
     * @param ctx the ctx
     * @param nettyRequest the nettyRequest
     * @param request the request
     * @param match the match
     * @param filterHeaders headers collected by request filters, merged into the response
     */
    private void handleBusiness(ChannelHandlerContext ctx, FullHttpRequest nettyRequest,
                                RequestContext request, RouteMatch match,
                                Map<String, String> filterHeaders) {
        RequestScopeContext.begin(); // Start the request scope.
        Response webResponse = new DefaultResponse();
        if (filterHeaders != null) {
            filterHeaders.forEach(webResponse::header);
        }
        try {
            Request webRequest = new DefaultRequest(request, match.getPathParams());
            Context context = new DefaultContext(webRequest, webResponse);
            WebContextHolder.set(context);

            Route route = match.getRoute();
            CompiledRoute compiled = compiledRoutes.get(route);
            InterceptorChain chain = compiled == null
                    ? new InterceptorChain(interceptors, context, route)
                    : new InterceptorChain(compiled.staticInterceptors(),
                            compiled.dynamicInterceptors(), context, route);
            Object result = null;
            Throwable failure = null;
            try {
                if (chain.beforeHandle()) {
                    result = compiled == null
                            ? match.getRoute().getMethod().invoke(match.getRoute().getController(),
                                    argumentResolver.resolve(route.getMethod(), request,
                                            match.getPathParams(), context, route.getController()))
                            : compiled.invoke(request, match.getPathParams(), context);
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
            ResponseWriter.writeBody(serializationMapper, ctx, nettyRequest, status, body,
                    webResponse.headers());
        } catch (Throwable t) {
            if (t instanceof ValidationException) {
                ResponseWriter.writeJson(serializationMapper, ctx, nettyRequest,
                        HttpResponseStatus.BAD_REQUEST, ((ValidationException) t).toResponseBody(),
                        webResponse.headers());
            } else {
                LOG.error("Request handling failed: " + request.getMethod() + " " + request.getPath(), t);
                HttpResponseStatus status = t instanceof MultipartException
                        ? HttpResponseStatus.valueOf(((MultipartException) t).status())
                        : HttpResponseStatus.INTERNAL_SERVER_ERROR;
                ResponseWriter.writeError(serializationMapper, ctx, nettyRequest, status, t,
                        webResponse.headers());
            }
        } finally {
            WebContextHolder.clear(); // Remove the thread-local context to prevent leaks.
            RequestScopeContext.end(); // End the request scope to prevent value leaks.
            request.cleanup(); // Remove temporary files created by multipart parsing.
            ReferenceCountUtil.release(nettyRequest); // Balance the retained aggregated request.
        }
    }
}
