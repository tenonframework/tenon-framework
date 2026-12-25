package com.example.proto.client;

import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.web.Request;
import org.tenonframework.web.mark.Controller;

import java.util.Map;
import java.util.UUID;

/**
 * HTTP endpoint that delegates to the protobuf {@code example.proto.Greeter} gRPC service.
 *
 * @author Tang
 */
@Controller
@Path("/proto-greeter")
public class ProtoGreeterController {

    private final ProtoGreeterConsumer consumer;

    /**
     * Creates the controller with the proto consumer bean.
     * @param consumer the consumer creating the generated gRPC stub
     */
    @Inject
    public ProtoGreeterController(ProtoGreeterConsumer consumer) {
        this.consumer = consumer;
    }

    /**
     * Calls the remote protobuf greeter with an optional {@code name} query parameter and trace id.
     *
     * @param name optional caller name, defaults to {@code Tenon}
     * @param request the current HTTP request
     * @return the remote reply, echoed trace id and provider instance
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
