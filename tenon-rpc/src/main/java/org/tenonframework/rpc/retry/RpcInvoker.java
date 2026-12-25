package org.tenonframework.rpc.retry;

import com.google.inject.Inject;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Destroy;
import org.tenonframework.rpc.config.RpcConfiguration;
import org.tenonframework.rpc.context.RpcContext;
import org.tenonframework.rpc.exception.RpcException;
import org.tenonframework.rpc.message.RpcRequest;
import org.tenonframework.rpc.message.RpcResponse;
import org.tenonframework.rpc.transport.RpcTransport;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Applies deadlines, retries and ThreadValue metadata propagation around a {@link RpcTransport}.
 *
 * <p>Transports that declare {@link RpcTransport#supportsTimeout()} are called directly with
 * the resolved deadline. Other transports run on an internal daemon executor so a blocking
 * implementation cannot hang the caller past the configured timeout.</p>
 *
 * @author Tang
 */
public final class RpcInvoker implements AutoCloseable {

    private static final Log LOG = LogFactory.getLog(RpcInvoker.class);

    private final RpcConfiguration config;
    private final RpcTransport transport;
    private final ExecutorService timeoutExecutor;

    /**
     * Creates an invoker with the given configuration and transport.
     * @param config the RPC configuration
     * @param transport the transport
     */
    @Inject
    public RpcInvoker(RpcConfiguration config, RpcTransport transport) {
        if (config == null || transport == null) {
            throw new IllegalArgumentException("config and transport must not be null");
        }
        this.config = config;
        this.transport = transport;
        this.timeoutExecutor = transport.supportsTimeout() ? null : Executors.newCachedThreadPool(
                new ThreadFactory() {
                    private final AtomicInteger sequence = new AtomicInteger();

                    @Override
                    public Thread newThread(Runnable runnable) {
                        Thread thread = new Thread(runnable,
                                "tenon-rpc-timeout-" + sequence.incrementAndGet());
                        thread.setDaemon(true);
                        return thread;
                    }
                });
    }

    /**
     * Returns the active configuration.
     * @return the configuration
     */
    public RpcConfiguration configuration() {
        return config;
    }

    /**
     * Returns the active transport.
     * @return the transport
     */
    public RpcTransport transport() {
        return transport;
    }

    /**
     * Invokes a remote method with deadline, retry and metadata propagation.
     * @param request the request
     * @return the successful response
     * @throws RpcException when the call fails after all attempts
     */
    public RpcResponse invoke(RpcRequest request) {
        long timeout = request.timeoutMillis() > 0 ? request.timeoutMillis() : config.getTimeoutMillis();
        int retries = request.retries() >= 0 ? request.retries() : config.getRetries();
        Map<String, String> logical = new LinkedHashMap<>(RpcContext.headers());
        logical.putAll(request.headers());
        Map<String, String> wire = toWireHeaders(logical);
        RpcRequest resolved = request.withHeaders(wire).withTimeoutMillis(timeout);

        Throwable last = null;
        for (int attempt = 0; attempt <= retries; attempt++) {
            try {
                return RpcContext.callWith(logical, () -> invokeOnce(resolved, timeout));
            } catch (Throwable failure) {
                last = failure;
                if (attempt >= retries || !isRetryable(failure)) {
                    break;
                }
                LOG.debug("Retrying RPC " + resolved.service() + "#" + resolved.method()
                        + " (attempt " + (attempt + 1) + "/" + retries + "): " + failure.getMessage());
                if (!sleep(config.getRetryDelayMillis())) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        if (last instanceof RuntimeException) {
            throw (RuntimeException) last;
        }
        if (last instanceof Error) {
            throw (Error) last;
        }
        throw new RpcException("RPC_FAILED", "RPC call failed: "
                + resolved.service() + "#" + resolved.method(), last);
    }

    private RpcResponse invokeOnce(RpcRequest request, long timeout) throws Exception {
        RpcResponse response = transport.supportsTimeout()
                ? transport.invoke(request)
                : invokeWithDeadline(request, timeout);
        if (response == null) {
            throw new RpcException("NO_RESPONSE",
                    "Transport returned no response for " + request.service() + "#" + request.method(),
                    true);
        }
        if (!response.isSuccess()) {
            Throwable error = response.error();
            if (error instanceof RuntimeException) {
                throw (RuntimeException) error;
            }
            if (error instanceof Error) {
                throw (Error) error;
            }
            if (error instanceof Exception) {
                throw (Exception) error;
            }
            throw new RpcException("RPC_FAILED", error.getMessage(), error);
        }
        return response;
    }

    private RpcResponse invokeWithDeadline(RpcRequest request, long timeout) throws Exception {
        Callable<RpcResponse> task = () -> transport.invoke(request);
        Future<RpcResponse> future = timeoutExecutor.submit(RpcContext.wrap(task));
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new RpcException("DEADLINE_EXCEEDED",
                    "RPC call timed out after " + timeout + " ms: "
                            + request.service() + "#" + request.method(), true, e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new RpcException("RPC_FAILED", cause.getMessage(), cause);
        }
    }

    private boolean isRetryable(Throwable failure) {
        if (failure instanceof RpcException) {
            RpcException rpc = (RpcException) failure;
            if (!rpc.retryable()) {
                return false;
            }
            String status = rpc.status().toLowerCase(Locale.ROOT);
            return config.getRetryOn().contains("all")
                    || config.getRetryOn().contains(status)
                    || config.getRetryOn().contains(categoryOf(status));
        }
        if (failure instanceof TimeoutException) {
            return config.getRetryOn().contains("timeout");
        }
        if (failure instanceof IOException) {
            return config.getRetryOn().contains("connect");
        }
        return false;
    }

    private static String categoryOf(String status) {
        if (status.contains("deadline") || status.contains("timeout")) {
            return "timeout";
        }
        if (status.contains("unavailable")) {
            return "unavailable";
        }
        if (status.contains("connect") || status.contains("connection")) {
            return "connect";
        }
        return status;
    }

    private static Map<String, String> toWireHeaders(Map<String, String> logical) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : logical.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            result.put(RpcContext.enabled()
                    ? RpcContext.wireKey(entry.getKey()) : entry.getKey(), entry.getValue());
        }
        return result;
    }

    private static boolean sleep(long millis) {
        if (millis <= 0) {
            return true;
        }
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            return false;
        }
    }

    /**
     * Releases the internal timeout executor on application shutdown.
     */
    @Destroy
    @Override
    public void close() {
        if (timeoutExecutor != null) {
            timeoutExecutor.shutdown();
        }
    }
}
