package com.example.websocket;

import jakarta.websocket.ClientEndpoint;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.OnMessage;
import jakarta.websocket.Session;
import jakarta.websocket.WebSocketContainer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tenonframework.test.http.TenonHttpServer;

import java.net.URI;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies JSR-356 WebSocket handshake and message exchange on both Undertow and Tomcat,
 * while ordinary HTTP requests keep flowing through the MVC dispatcher.
 *
 * @author Tang
 */
class JakartaWebSocketTest {

    @ClientEndpoint
    public static final class EchoClient {
        static final BlockingQueue<String> MESSAGES = new LinkedBlockingQueue<>();

        /**
         * Collects echoed text frames.
         * @param message the received message
         */
        @OnMessage
        public void onMessage(String message) {
            MESSAGES.add(message);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"undertow", "tomcat"})
    void echoRoundTripAcrossProviders(String provider) throws Exception {
        EchoClient.MESSAGES.clear();
        int closesBefore = EchoWebSocketEndpoint.CLOSES.get();
        TenonHttpServer server = null;
        Session session = null;
        try {
            server = TenonHttpServer.startWithProvider(
                    JakartaWebSocketTest.class, provider, "com.example.websocket");
            assertEquals(provider, server.server().name());

            WebSocketContainer client = ContainerProvider.getWebSocketContainer();
            session = client.connectToServer(EchoClient.class,
                    URI.create("ws://127.0.0.1:" + server.server().boundPort() + "/ws/echo"));
            session.getBasicRemote().sendText("hello-" + provider);
            String echoed = EchoClient.MESSAGES.poll(5, TimeUnit.SECONDS);
            assertEquals("echo:hello-" + provider, echoed, provider + " echo response");

            assertEquals(404, server.get("/definitely-not-found").statusCode(),
                    provider + " HTTP route must still work");
        } finally {
            if (session != null) {
                session.close();
            }
            if (server != null) {
                server.close();
            }
        }
        int closesAfter = EchoWebSocketEndpoint.CLOSES.get();
        assertTrue(closesAfter >= closesBefore + 1,
                provider + " endpoint onClose should fire (before=" + closesBefore
                        + ", after=" + closesAfter + ")");
    }
}
