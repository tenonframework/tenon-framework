package com.example.staticres.web;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

import java.util.Collections;
import java.util.Map;

/**
 * Controller under the static path pattern, used to verify that a missing static file falls
 * through to normal route matching.
 *
 * @author Tang
 */
@Controller
@Path("/assets")
public class AssetsController {

    /**
     * Returns a marker when no static file matched the request.
     * @return the response body
     */
    @GET
    @Path("/route")
    public Map<String, Object> route() {
        return Collections.singletonMap("from", "controller");
    }
}
