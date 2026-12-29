package com.example.plugin.controller;

import com.example.mavenplugin.plugin.GreeterApi;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JAX-RS controller contributed at runtime by {@link com.example.plugin.GreeterPlugin}.
 *
 * <p>The host scans this instance when the plugin calls
 * {@link org.tenonframework.plugin.PluginContext#registerController(Object)} and removes its
 * routes again when the plugin is unloaded, so requests to this path return 404 afterwards.</p>
 *
 * @author Tang
 */
@Path("/api/plugin/greeter")
public final class GreeterController {

    private final GreeterApi greeter;

    /**
     * Creates the controller.
     * @param greeter the plugin implementation backing this route
     */
    public GreeterController(GreeterApi greeter) {
        this.greeter = greeter;
    }

    /**
     * Greets a visitor through the plugin's dynamic route.
     * @param name optional visitor name
     * @return JSON payload
     */
    @GET
    @Path("/greet")
    public Object greet(@QueryParam("name") String name) {
        Map<String, Object> body = new LinkedHashMap<>();
        String visitor = name == null || name.isBlank() ? "Tenon" : name.trim();
        body.put("message", greeter.greet(visitor));
        body.put("route", "GET /api/plugin/greeter/greet");
        body.put("owner", "greeter");
        return body;
    }
}
