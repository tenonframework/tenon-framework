package com.example.websocket.controller;

import com.google.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;
import org.tenonframework.web.websocket.WebSocketSessionRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain MVC controller proving that WebSocket upgrades and JAX-RS routes share one port.
 * Ordinary HTTP requests still reach the routing layer unchanged.
 *
 * @author Tang
 */
@Controller
@Path("/api/status")
public class StatusController {

    @Inject
    private WebSocketSessionRegistry registry;

    /**
     * Returns the number of sessions per endpoint, serialized as JSON.
     * @return the status view
     */
    @GET
    public Object status() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpoints", List.of("/ws/chat", "/ws/echo"));
        result.put("chatSessions", registry.sessions("/ws/chat").size());
        result.put("echoSessions", registry.sessions("/ws/echo").size());
        return result;
    }
}
