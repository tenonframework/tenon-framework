package com.example.websocket.endpoint;

import org.tenonframework.web.websocket.WebSocketHandler;
import org.tenonframework.web.websocket.WebSocketMessage;
import org.tenonframework.web.websocket.WebSocketSession;

/**
 * Echo endpoint registered programmatically by a {@code @Bean} factory method instead of
 * component scanning; see {@code com.example.websocket.config.WebSocketBeans}.
 *
 * <p>Useful for isolating frame-level behavior from chat broadcasting: text frames are
 * prefixed with {@code echo:}, binary frames are returned unchanged, and ping frames are
 * answered with a pong.</p>
 *
 * @author Tang
 */
public class EchoEndpoint implements WebSocketHandler {

    @Override
    public String getPath() {
        return "/ws/echo";
    }

    @Override
    public void onOpen(WebSocketSession session) {
        session.send("echo-ready:" + session.getId());
    }

    @Override
    public void onMessage(WebSocketSession session, WebSocketMessage message) {
        if (message.isText()) {
            session.send("echo:" + message.getText());
        } else if (message.isBinary()) {
            session.send(message.getBytes());
        } else if (message.getType() == WebSocketMessage.Type.PING) {
            session.pong();
        }
    }
}
