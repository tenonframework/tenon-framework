package com.example.websocket;

import org.junit.jupiter.api.Test;
import org.tenonframework.test.http.TenonHttpServer;
import org.tenonframework.test.mark.TenonTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end WebSocket tests against a real Tenon server using the JDK HTTP client.
 *
 * @author Tang
 */
@TenonTest(basePackages = {"com.example.websocket"})
class WebSocketHttpTest {

    @Test
    void echoesTextOverRealConnection() throws Exception {
        try (TenonHttpServer server = TenonHttpServer.start(WebSocketHttpTest.class)) {
            String uri = server.baseUri().replaceFirst("^http", "ws") + "/ws";
            List<String> received = new CopyOnWriteArrayList<>();
            CountDownLatch opened = new CountDownLatch(1);
            CountDownLatch message = new CountDownLatch(1);
            WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                    .subprotocols("chat")
                    .buildAsync(URI.create(uri), new WebSocket.Listener() {
                        @Override
                        public void onOpen(WebSocket webSocket) {
                            opened.countDown();
                            WebSocket.Listener.super.onOpen(webSocket);
                        }

                        @Override
                        public CompletionStage<?> onText(WebSocket webSocket,
                                                         CharSequence data, boolean last) {
                            received.add(data.toString());
                            message.countDown();
                            webSocket.request(1);
                            return null;
                        }
                    }).get(10, TimeUnit.SECONDS);
            assertTrue(opened.await(10, TimeUnit.SECONDS));
            socket.sendText("hello", true).get(10, TimeUnit.SECONDS);
            assertTrue(message.await(10, TimeUnit.SECONDS));
            assertEquals("echo:hello", received.get(0));
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void broadcastReachesEveryConnection() throws Exception {
        try (TenonHttpServer server = TenonHttpServer.start(WebSocketHttpTest.class)) {
            String uri = server.baseUri().replaceFirst("^http", "ws") + "/ws";
            List<String> first = new CopyOnWriteArrayList<>();
            List<String> second = new CopyOnWriteArrayList<>();
            CountDownLatch opened = new CountDownLatch(2);
            CountDownLatch delivered = new CountDownLatch(2);
            WebSocket a = connect(uri, first, opened, delivered);
            WebSocket b = connect(uri, second, opened, delivered);
            assertTrue(opened.await(10, TimeUnit.SECONDS));
            a.sendText("broadcast:news", true).get(10, TimeUnit.SECONDS);
            assertTrue(delivered.await(10, TimeUnit.SECONDS));
            assertTrue(first.contains("broadcast:news"));
            assertTrue(second.contains("broadcast:news"));
            a.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(10, TimeUnit.SECONDS);
            b.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(10, TimeUnit.SECONDS);
        }
    }

    private static WebSocket connect(String uri, List<String> received,
                                     CountDownLatch opened, CountDownLatch delivered) throws Exception {
        return HttpClient.newHttpClient().newWebSocketBuilder()
                .subprotocols("chat")
                .buildAsync(URI.create(uri), new WebSocket.Listener() {
                    @Override
                    public void onOpen(WebSocket webSocket) {
                        opened.countDown();
                        WebSocket.Listener.super.onOpen(webSocket);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket,
                                                     CharSequence data, boolean last) {
                        received.add(data.toString());
                        delivered.countDown();
                        webSocket.request(1);
                        return null;
                    }
                }).get(10, TimeUnit.SECONDS);
    }
}
