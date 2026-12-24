package com.example.websocket;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpResponse;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.websocket.WebSocketConfiguration;
import org.tenonframework.web.websocket.WebSocketFrameHandler;
import org.tenonframework.web.websocket.WebSocketHandler;
import org.tenonframework.web.websocket.WebSocketMessage;
import org.tenonframework.web.websocket.WebSocketPipelineCustomizer;
import org.tenonframework.web.websocket.WebSocketSession;
import org.tenonframework.web.websocket.WebSocketSessionRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Embedded-channel tests for handshake, frame dispatch, close lifecycle and pipeline setup.
 *
 * @author Tang
 */
class WebSocketFrameHandlerTest {

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final List<EmbeddedChannel> channels = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (EmbeddedChannel channel : channels) {
            channel.finishAndReleaseAll();
        }
        pool.shutdownNow();
    }

    private EmbeddedChannel channel(WebSocketConfiguration config,
                                    WebSocketSessionRegistry registry,
                                    WebSocketHandler endpoint) {
        EmbeddedChannel channel = new EmbeddedChannel();
        channels.add(channel);
        channel.pipeline().addLast(new HttpServerCodec());
        channel.pipeline().addLast(new HttpObjectAggregator(65536));
        WebSocketPipelineCustomizer customizer = new WebSocketPipelineCustomizer(
                config, registry, Collections.singletonList(endpoint));
        customizer.customize(channel.pipeline(), pool);
        return channel;
    }

    private void handshake(EmbeddedChannel channel, String uri) {
        FullHttpRequest request = new io.netty.handler.codec.http.DefaultFullHttpRequest(
                HttpVersion.HTTP_1_1, HttpMethod.GET, uri);
        request.headers().set(HttpHeaderNames.HOST, "localhost");
        request.headers().set(HttpHeaderNames.UPGRADE, "websocket");
        request.headers().set(HttpHeaderNames.CONNECTION, "Upgrade");
        request.headers().set(HttpHeaderNames.SEC_WEBSOCKET_KEY, "dGhlIHNhbXBsZSBub25jZQ==");
        request.headers().set(HttpHeaderNames.SEC_WEBSOCKET_VERSION, "13");
        channel.writeInbound(request);
        Object response = channel.readOutbound();
        assertNotNull(response, "handshake response missing");
        if (response instanceof io.netty.buffer.ByteBuf) {
            io.netty.buffer.ByteBuf encoded = (io.netty.buffer.ByteBuf) response;
            assertTrue(encoded.toString(java.nio.charset.StandardCharsets.US_ASCII)
                    .contains("101 Switching Protocols"));
            encoded.release();
        } else {
            assertEquals(101, ((HttpResponse) response).status().code());
            io.netty.util.ReferenceCountUtil.release(response);
        }
    }

    @Test
    void handshakeOpensSessionAndDispatchesFrames() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setDispatchToBusinessPool(false);
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        RecordingHandler endpoint = new RecordingHandler();
        EmbeddedChannel channel = channel(config, registry, endpoint);
        handshake(channel, "/ws");

        assertEquals(1, registry.size());
        assertEquals(1, endpoint.opened.size());
        assertEquals("/ws", endpoint.opened.get(0));

        channel.writeInbound(new TextWebSocketFrame("hello"));
        assertEquals(1, endpoint.messages.size());
        assertEquals("TEXT:hello", endpoint.messages.get(0));
        assertEquals("ack:hello", endpoint.acks.get(0));

        channel.close();
        assertEquals(0, registry.size());
        assertEquals(1, endpoint.closed.size());
        assertEquals("1000:", endpoint.closed.get(0));
    }

    @Test
    void closeFrameCarriesStatusAndReason() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setDispatchToBusinessPool(false);
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        RecordingHandler endpoint = new RecordingHandler();
        EmbeddedChannel channel = channel(config, registry, endpoint);
        handshake(channel, "/ws");
        channel.writeInbound(new CloseWebSocketFrame(1001, "going away"));
        channel.close();
        assertEquals("1001:going away", endpoint.closed.get(0));
        assertFalse(registry.sessions().iterator().hasNext());
    }

    @Test
    void endpointPathPatternIsHonoured() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setDispatchToBusinessPool(false)
                .setCheckStartsWith(true);
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        RecordingHandler endpoint = new RecordingHandler() {
            @Override
            public String getPath() {
                return "/ws/chat";
            }
        };
        EmbeddedChannel channel = channel(config, registry, endpoint);
        handshake(channel, "/ws/chat");
        assertEquals(1, endpoint.opened.size());
        channel.writeInbound(new TextWebSocketFrame("hi"));
        assertEquals(1, endpoint.messages.size());
    }

    @Test
    void nonMatchingEndpointDoesNotReceiveCallbacks() {
        WebSocketConfiguration config = new WebSocketConfiguration()
                .setDispatchToBusinessPool(false)
                .setCheckStartsWith(true);
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        RecordingHandler endpoint = new RecordingHandler() {
            @Override
            public String getPath() {
                return "/ws/chat";
            }
        };
        EmbeddedChannel channel = channel(config, registry, endpoint);
        handshake(channel, "/ws/system");
        assertEquals(1, registry.size());
        assertTrue(endpoint.opened.isEmpty());
    }

    @Test
    void disabledConfigInstallsNoHandler() {
        WebSocketConfiguration config = new WebSocketConfiguration().setEnabled(false);
        WebSocketPipelineCustomizer customizer = new WebSocketPipelineCustomizer(
                config, new WebSocketSessionRegistry(), Collections.emptyList());
        EmbeddedChannel channel = new EmbeddedChannel();
        channels.add(channel);
        customizer.customize(channel.pipeline(), pool);
        assertNull(channel.pipeline().get(WebSocketServerProtocolHandler.class));
        assertNull(channel.pipeline().get(WebSocketFrameHandler.class));
    }

    @Test
    void idleTimeoutAddsIdleStateHandler() {
        WebSocketConfiguration config = new WebSocketConfiguration().setIdleTimeoutSeconds(5);
        WebSocketPipelineCustomizer customizer = new WebSocketPipelineCustomizer(
                config, new WebSocketSessionRegistry(), Collections.emptyList());
        EmbeddedChannel channel = new EmbeddedChannel();
        channels.add(channel);
        customizer.customize(channel.pipeline(), pool);
        assertNotNull(channel.pipeline().get(IdleStateHandler.class));
        assertNotNull(channel.pipeline().get(WebSocketServerProtocolHandler.class));
    }

    /** Records endpoint callbacks for assertions. */
    private static class RecordingHandler implements WebSocketHandler {
        final List<String> opened = new ArrayList<>();
        final List<String> messages = new ArrayList<>();
        final List<String> acks = new ArrayList<>();
        final List<String> closed = new ArrayList<>();

        @Override
        public void onOpen(WebSocketSession session) {
            opened.add(session.getPath());
        }

        @Override
        public void onMessage(WebSocketSession session, WebSocketMessage message) {
            messages.add(message.getType() + ":" + (message.isText() ? message.getText() : ""));
            if (message.isText()) {
                String ack = "ack:" + message.getText();
                acks.add(ack);
                session.send(ack);
            }
        }

        @Override
        public void onClose(WebSocketSession session, int statusCode, String reason) {
            closed.add(statusCode + ":" + reason);
        }
    }
}
