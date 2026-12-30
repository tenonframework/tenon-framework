package org.tenonframework.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.core.thread.ThreadValue;
import org.tenonframework.ioc.scope.RequestScopeContext;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.ArgumentResolver;
import org.tenonframework.web.adapt.CompiledRoute;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.adapt.RequestContext;
import org.tenonframework.web.adapt.StreamBody;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.config.ProxyTrustConfig;
import org.tenonframework.web.context.DefaultContext;
import org.tenonframework.web.context.DefaultRequest;
import org.tenonframework.web.context.DefaultResponse;
import org.tenonframework.web.context.WebContextHolder;
import org.tenonframework.web.filter.RequestFilter;
import org.tenonframework.web.intercept.Interceptor;
import org.tenonframework.web.intercept.InterceptorChain;
import org.tenonframework.web.multipart.MultipartException;
import org.tenonframework.web.route.Route;
import org.tenonframework.web.route.RouteMatch;
import org.tenonframework.web.route.RouteTrie;
import org.tenonframework.web.validation.ValidationException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Container-neutral MVC request pipeline shared by Undertow and Tomcat providers.
 *
 * <p>Executes directly on the container's worker thread: no separate business pool, queue,
 * limiter or admission counters. Handles request filters, routing, {@link ThreadValue} scope,
 * interceptors, argument binding, validation and response serialization.</p>
 *
 * @author Tang
 */
public final class RequestDispatcher {

    private static final Log LOG = LogFactory.getLog(RequestDispatcher.class);
    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_INTERNAL_ERROR = 500;

    private final RouteTrie routes;
    private final Map<Route, CompiledRoute> compiledRoutes;
    private final ObjectMapper serializationMapper;
    private final ArgumentResolver argumentResolver;
    private final List<Interceptor> interceptors;
    private final List<RequestFilter> requestFilters;
    private final MultipartConfig multipartConfig;
    private final ProxyTrustConfig proxyTrustConfig;
    private final DynamicRoutes dynamicRoutes;

    /**
     * Creates a dispatcher bound to the compiled route table and shared MVC runtime.
     * @param routes the compiled route trie
     * @param compiledRoutes precompiled controller invokers
     * @param serializationMapper the configured JSON mapper
     * @param argumentResolver the argument binder
     * @param interceptors sorted interceptors
     * @param requestFilters sorted request filters
     * @param multipartConfig the multipart configuration
     */
    public RequestDispatcher(RouteTrie routes, Map<Route, CompiledRoute> compiledRoutes,
                             ObjectMapper serializationMapper, ArgumentResolver argumentResolver,
                             List<Interceptor> interceptors, List<RequestFilter> requestFilters,
                             MultipartConfig multipartConfig) {
        this(routes, compiledRoutes, serializationMapper, argumentResolver, interceptors,
                requestFilters, multipartConfig, ProxyTrustConfig.disabled(), null);
    }

    RequestDispatcher(RouteTrie routes, Map<Route, CompiledRoute> compiledRoutes,
                      ObjectMapper serializationMapper, ArgumentResolver argumentResolver,
                      List<Interceptor> interceptors, List<RequestFilter> requestFilters,
                      MultipartConfig multipartConfig, DynamicRoutes dynamicRoutes) {
        this(routes, compiledRoutes, serializationMapper, argumentResolver, interceptors,
                requestFilters, multipartConfig, ProxyTrustConfig.disabled(), dynamicRoutes);
    }

    RequestDispatcher(RouteTrie routes, Map<Route, CompiledRoute> compiledRoutes,
                      ObjectMapper serializationMapper, ArgumentResolver argumentResolver,
                      List<Interceptor> interceptors, List<RequestFilter> requestFilters,
                      MultipartConfig multipartConfig, ProxyTrustConfig proxyTrustConfig,
                      DynamicRoutes dynamicRoutes) {
        this.routes = routes;
        this.compiledRoutes = compiledRoutes == null ? Collections.emptyMap() : compiledRoutes;
        this.serializationMapper = serializationMapper;
        this.argumentResolver = argumentResolver;
        this.interceptors = interceptors == null ? Collections.emptyList() : interceptors;
        this.requestFilters = requestFilters == null ? Collections.emptyList() : requestFilters;
        this.multipartConfig = multipartConfig == null ? new MultipartConfig() : multipartConfig;
        this.proxyTrustConfig = proxyTrustConfig == null
                ? ProxyTrustConfig.disabled() : proxyTrustConfig;
        this.dynamicRoutes = dynamicRoutes;
    }

    /**
     * Handles one inbound HTTP exchange on the container's worker thread.
     * @param exchange the container-neutral exchange
     */
    public void handle(HttpExchange exchange) {
        ThreadValue.runInScope(() -> handleScoped(exchange));
    }

    private void handleScoped(HttpExchange exchange) {
        RequestContext request = null;
        try {
            if (!multipartConfig.isEnabled() && exchange.isMultipart()) {
                writeJson(exchange, HTTP_BAD_REQUEST,
                        Collections.singletonMap("error", "Multipart uploads are disabled"),
                        Collections.emptyMap());
                return;
            }
            request = new RequestContext(exchange, exchange.remoteAddress(), multipartConfig,
                    proxyTrustConfig);

            // Filters need a mutable Response/Context to short-circuit with headers. When no
            // filters are registered (the common case), skip those three objects and carry an
            // empty header map into the business response.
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
                        if (webResponse.hasBody()) {
                            writeResult(exchange, webResponse.status(), webResponse.body(),
                                    webResponse.headers());
                        } else {
                            writeEmpty(exchange, webResponse.status(), webResponse.headers());
                        }
                        return;
                    }
                }
                if (!webResponse.headers().isEmpty()) {
                    filterHeaders = new LinkedHashMap<>(webResponse.headers());
                }
            }

            String method = request.getMethod();
            String path = request.getPath();
            RouteMatch match = routes.match(method, path);
            if (match == null && dynamicRoutes != null) {
                match = dynamicRoutes.match(method, path);
            }
            if (match == null && "HEAD".equalsIgnoreCase(method)) {
                match = routes.match("GET", path);
                if (match == null && dynamicRoutes != null) {
                    match = dynamicRoutes.match("GET", path);
                }
            }
            if (match == null) {
                writeJson(exchange, HTTP_NOT_FOUND,
                        Collections.singletonMap("error", "not found"),
                        webResponse == null ? filterHeaders : webResponse.headers());
                return;
            }
            handleBusiness(exchange, request, match, filterHeaders);
        } catch (Throwable t) {
            LOG.error("Request handling failed: " + exchange.uri(), t);
            int status = t instanceof MultipartException e ? e.status() : HTTP_INTERNAL_ERROR;
            writeError(exchange, status, t, Collections.emptyMap());
        } finally {
            if (request != null) {
                request.cleanup();
            }
        }
    }

    /**
     * Executes controller logic with structured {@link ThreadValue} scope, request scope and
     * interceptor chain.
     */
    private void handleBusiness(HttpExchange exchange, RequestContext request, RouteMatch match,
                                Map<String, String> filterHeaders) {
        RequestScopeContext.begin();
        Response webResponse = new DefaultResponse();
        if (filterHeaders != null) {
            filterHeaders.forEach(webResponse::header);
        }
        try {
            Request webRequest = new DefaultRequest(request, match.getPathParams());
            Context context = new DefaultContext(webRequest, webResponse);
            WebContextHolder.set(context);

            Route route = match.getRoute();
            boolean dynamic = !compiledRoutes.containsKey(route);
            CompiledRoute compiled = dynamic
                    ? (dynamicRoutes == null ? null : dynamicRoutes.compiled(route))
                    : compiledRoutes.get(route);
            InterceptorChain chain = compiled == null
                    ? new InterceptorChain(interceptors, context, route)
                    : new InterceptorChain(compiled.staticInterceptors(),
                            compiled.dynamicInterceptors(), context, route);
            Object result = null;
            Throwable failure = null;
            try {
                if (chain.beforeHandle()) {
                    ClassLoader controllerLoader = route.getController().getClass().getClassLoader();
                    Thread thread = Thread.currentThread();
                    boolean switchLoader = dynamic && controllerLoader != null
                            && controllerLoader != thread.getContextClassLoader();
                    ClassLoader previousLoader = switchLoader
                            ? thread.getContextClassLoader() : null;
                    if (switchLoader) {
                        thread.setContextClassLoader(controllerLoader);
                    }
                    try {
                        result = compiled == null
                                ? route.getMethod().invoke(route.getController(),
                                        argumentResolver.resolve(route.getMethod(), request,
                                                match.getPathParams(), context, route.getController()))
                                : compiled.invoke(request, match.getPathParams(), context);
                    } finally {
                        if (switchLoader) {
                            thread.setContextClassLoader(previousLoader);
                        }
                    }
                    chain.afterHandle(result);
                }
            } catch (Throwable t) {
                failure = t;
                throw t;
            } finally {
                chain.finalProcess(failure);
            }

            Object body = webResponse.hasBody() ? webResponse.body() : result;
            writeResult(exchange, webResponse.status(), body, webResponse.headers());
        } catch (Throwable t) {
            if (t instanceof ValidationException validation) {
                writeJson(exchange, HTTP_BAD_REQUEST, validation.toResponseBody(),
                        webResponse.headers());
            } else {
                LOG.error("Request handling failed: " + request.getMethod() + " " + request.getPath(), t);
                int status = t instanceof MultipartException e ? e.status() : HTTP_INTERNAL_ERROR;
                writeError(exchange, status, t, webResponse.headers());
            }
        } finally {
            WebContextHolder.clear();
            RequestScopeContext.end();
            exchange.close();
        }
    }

    private void writeJson(HttpExchange exchange, int status, Object body,
                           Map<String, String> headers) {
        try {
            exchange.writeJson(serializationMapper, status, body, headers);
        } finally {
            exchange.close();
        }
    }

    private void writeEmpty(HttpExchange exchange, int status, Map<String, String> headers) {
        try {
            exchange.writeEmpty(status, headers);
        } finally {
            exchange.close();
        }
    }

    private void writeResult(HttpExchange exchange, int status, Object body,
                             Map<String, String> headers) {
        try {
            if (body instanceof RawBody raw) {
                exchange.writeRaw(status, headers, raw.contentType(), raw.content(), raw.filename());
            } else if (body instanceof StreamBody stream) {
                exchange.writeStream(status, headers, stream);
            } else {
                exchange.writeJson(serializationMapper, status, body, headers);
            }
        } finally {
            exchange.close();
        }
    }

    private void writeError(HttpExchange exchange, int status, Throwable t,
                            Map<String, String> headers) {
        // The full stack trace is logged server-side; responses carry only a generic message
        // so internal exception details and request values are never echoed to clients.
        String message = t instanceof MultipartException
                ? "invalid multipart request" : "internal error";
        writeJson(exchange, status, Collections.singletonMap("error", message), headers);
    }
}
