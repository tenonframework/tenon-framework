package com.example.grpc.client;

import com.example.grpc.api.Greeter;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.rpc.context.RpcContext;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Service bean that calls the remote {@link Greeter} through the injected RPC proxy.
 *
 * <p>The {@code trace-id} value is written into {@link RpcContext} and propagated to the server
 * through gRPC metadata. Repeated calls are distributed across providers discovered from etcd.</p>
 *
 * @author Tang
 */
@Component
public final class GreeterConsumer {

    private static final Log LOG = LogFactory.getLog(GreeterConsumer.class);

    // Injected by RpcModule's ProvisionListener because the field type is annotated with @Remote.
    private Greeter greeter;

    /**
     * Invokes the remote {@code greet} and {@code traceId} methods with the supplied trace id.
     *
     * @param name the caller name passed to the remote provider
     * @param traceId the trace id propagated through gRPC metadata
     * @return a map containing the reply, echoed trace id and provider metadata
     */
    public Map<String, Object> greet(String name, String traceId) {
        Map<String, String> headers = Collections.singletonMap("trace-id", traceId);
        String reply;
        String echoed;
        try {
            reply = RpcContext.callWith(headers, () -> greeter.greet(name));
            echoed = RpcContext.callWith(headers, greeter::traceId);
        } catch (Exception e) {
            throw new IllegalStateException("Remote Greeter call failed", e);
        }
        Map<String, String> serverInfo = greeter.serverInfo();
        LOG.info("rpc call name=[" + name + "] reply=[" + reply + "] trace-id=[" + echoed
                + "] server=" + serverInfo);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reply", reply);
        result.put("traceId", echoed);
        result.put("server", serverInfo);
        return result;
    }
}
