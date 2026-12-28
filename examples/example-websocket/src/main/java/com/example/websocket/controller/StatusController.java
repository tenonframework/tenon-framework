package com.example.websocket.controller;

import com.example.websocket.endpoint.ChatEndpoint;
import com.example.websocket.endpoint.EchoEndpoint;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;
import org.tenonframework.server.websocket.WebSocketSessionRegistry;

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

    /**
     * Returns the number of sessions per endpoint, serialized as JSON.
     * @return the status view
     */
    @GET
    public Object status() {
        WebSocketSessionRegistry registry = WebSocketSessionRegistry.global();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpoints", List.of(ChatEndpoint.PATH, EchoEndpoint.PATH));
        result.put("totalSessions", registry.size());
        result.put("chatSessions", registry.sessions(ChatEndpoint.PATH).size());
        result.put("echoSessions", registry.sessions(EchoEndpoint.PATH).size());
        return result;
    }
}
