package com.example.web.pathrule;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

import java.util.Collections;
import java.util.Map;

/**
 * Test-only controller whose paths are used to exercise path matching rules.
 *
 * @author Tang
 */
@Controller
@Path("/rule")
public class PathRuleController {

    /** @return the payload */
    @GET
    @Path("/api/orders")
    public Map<String, Object> orders() {
        return Collections.singletonMap("path", "orders");
    }

    /** @return the payload */
    @GET
    @Path("/api/health")
    public Map<String, Object> health() {
        return Collections.singletonMap("path", "health");
    }

    /** @return the payload */
    @GET
    @Path("/api/orders/internal/audit")
    public Map<String, Object> audit() {
        return Collections.singletonMap("path", "audit");
    }

    /** @return the payload */
    @GET
    @Path("/public/index")
    public Map<String, Object> index() {
        return Collections.singletonMap("path", "index");
    }
}
