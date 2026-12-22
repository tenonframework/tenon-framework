package com.example.cors.web;

import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.util.Collections;
import java.util.Map;

/**
 * Test-only controller used to verify CORS headers on actual requests.
 *
 * @author Tang
 */
@Controller
@Path("/cors")
public class CorsController {

    /**
     * Returns a simple payload.
     * @return the payload
     */
    @GET
    @Path("/ping")
    public Map<String, Object> ping() {
        return Collections.singletonMap("ok", true);
    }
}
