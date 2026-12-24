package com.example.websocket;

import com.google.inject.Inject;
import org.tenonframework.ioc.mark.Component;
import org.tenonframework.web.websocket.WebSocketHandler;
import org.tenonframework.web.websocket.WebSocketMessage;
import org.tenonframework.web.websocket.WebSocketSession;
import org.tenonframework.web.websocket.WebSocketSessionRegistry;

/**
 * Test endpoint that echoes frames and demonstrates broadcasting through the shared registry.
 *
 * @author Tang
 */
@Component
public class EchoWebSocketHandler implements WebSocketHandler {

    private final WebSocketSessionRegistry registry;

    /**
     * Creates the endpoint with the shared registry.
     * @param registry the registry
     */
    @Inject
    public EchoWebSocketHandler(WebSocketSessionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String getPath() {
        return "/ws/**";
    }

    @Override
    public void onMessage(WebSocketSession session, WebSocketMessage message) {
        if (message.isText()) {
            String text = message.getText();
            if (text.startsWith("broadcast:")) {
                registry.broadcast("/ws/**", "broadcast:" + text.substring("broadcast:".length()));
            } else {
                session.send("echo:" + text);
            }
        } else if (message.isBinary()) {
            session.send(message.getBytes());
        }
    }
}
