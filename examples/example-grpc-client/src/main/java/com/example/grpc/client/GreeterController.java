package com.example.grpc.client;

import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.web.Request;
import org.tenonframework.web.mark.Controller;

import java.util.Map;
import java.util.UUID;

/**
 * HTTP endpoint that delegates to the remote {@code example.Greeter} RPC service.
 *
 * @author Tang
 */
@Controller
@Path("/greeter")
public class GreeterController {

    private final GreeterConsumer consumer;

    /**
     * Creates the controller with the RPC consumer bean.
     * @param consumer the consumer holding the injected remote proxy
     */
    @Inject
    public GreeterController(GreeterConsumer consumer) {
        this.consumer = consumer;
    }

    /**
     * Calls the remote greeter with an optional {@code name} query parameter and trace id.
     *
     * <p>The {@code X-Trace-Id} header is propagated through {@code RpcContext} into gRPC
     * metadata; when absent, a short random id is generated for the request.</p>
     *
     * @param name optional caller name, defaults to {@code Tenon}
     * @param request the current HTTP request
     * @return the remote reply, echoed trace id and provider metadata
     */
    @GET
    public Map<String, Object> greet(@QueryParam("name") String name, Request request) {
        String caller = (name == null || name.isBlank()) ? "Tenon" : name;
        String traceId = request.header("X-Trace-Id");
        if (traceId == null || traceId.isBlank()) {
            traceId = "http-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return consumer.greet(caller, traceId);
    }
}
