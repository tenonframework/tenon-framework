package com.example.swagger.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

import java.util.Map;

/**
 * Diagnostics endpoint excluded from the public OpenAPI document by
 * {@code doc.swagger.exclude-paths: ["/api/internal/**"]}. It is still callable over HTTP.
 *
 * @author Tang
 */
@Controller
@Path("/api/internal")
@Tag(name = "internal", description = "Internal diagnostics")
public class InternalController {

    /**
     * Returns a simple health marker.
     * @return the health map
     */
    @GET
    @Path("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP");
    }
}
