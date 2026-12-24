package com.example.websocket;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tenonframework.web.websocket.WebSocketSession;
import org.tenonframework.web.websocket.WebSocketSessionRegistry;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the session registry and session write helpers.
 *
 * @author Tang
 */
class WebSocketSessionRegistryTest {

    private final List<EmbeddedChannel> channels = new ArrayList<>();

    private WebSocketSession session(String path) {
        EmbeddedChannel channel = new EmbeddedChannel();
        channels.add(channel);
        return new WebSocketSession(channel, path);
    }

    @AfterEach
    void closeChannels() {
        for (EmbeddedChannel channel : channels) {
            channel.finishAndReleaseAll();
        }
    }

    private static <T> T outbound(WebSocketSession session) {
        return ((EmbeddedChannel) session.getChannel()).readOutbound();
    }

    @Test
    void registersFindsAndUnregisters() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        WebSocketSession session = session("/ws/chat");
        registry.register(session);
        assertEquals(1, registry.size());
        assertEquals(session, registry.find(session.getId()));
        assertEquals(session, registry.unregister(session.getId()));
        assertEquals(0, registry.size());
        assertNull(registry.find(session.getId()));
    }

    @Test
    void sessionsAreFilteredByAntPattern() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        WebSocketSession chat = session("/ws/chat");
        WebSocketSession room = session("/ws/chat/42");
        WebSocketSession other = session("/ws/system");
        registry.register(chat);
        registry.register(room);
        registry.register(other);
        assertEquals(3, registry.sessions().size());
        assertEquals(2, registry.sessions("/ws/chat/**").size());
        assertEquals(1, registry.sessions("/ws/system").size());
        assertTrue(registry.sessions().contains(chat));
    }

    @Test
    void broadcastsTextAndBinaryToOpenSessions() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        WebSocketSession first = session("/ws/chat");
        WebSocketSession second = session("/ws/chat");
        WebSocketSession closed = session("/ws/chat");
        closed.getChannel().close();
        registry.register(first);
        registry.register(second);
        registry.register(closed);
        assertEquals(2, registry.broadcast("/ws/chat", "hello"));
        assertEquals("hello", ((TextWebSocketFrame) outbound(first)).text());
        assertEquals("hello", ((TextWebSocketFrame) outbound(second)).text());
        assertNull(outbound(closed));

        assertEquals(2, registry.broadcast("/ws/chat", new byte[]{1, 2, 3}));
        BinaryWebSocketFrame frame = outbound(first);
        assertEquals(3, frame.content().readableBytes());
        frame.release();
        BinaryWebSocketFrame other = outbound(second);
        other.release();
    }

    @Test
    void sendToTargetsOneSession() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        WebSocketSession target = session("/ws");
        registry.register(target);
        assertTrue(registry.sendTo(target.getId(), "ping"));
        assertFalse(registry.sendTo("missing", "ping"));
        assertEquals("ping", ((TextWebSocketFrame) outbound(target)).text());
    }

    @Test
    void closeAllRemovesEverySession() {
        WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
        WebSocketSession first = session("/ws");
        WebSocketSession second = session("/ws/chat");
        registry.register(first);
        registry.register(second);
        assertEquals(2, registry.closeAll());
        assertEquals(0, registry.size());
        assertFalse(first.isOpen());
        assertFalse(second.isOpen());
    }

    @Test
    void sessionAttributesAndHeaders() {
        WebSocketSession session = session("/ws/chat?token=abc");
        assertEquals("/ws/chat", session.getPath());
        assertEquals("/ws/chat?token=abc", session.getUri());
        assertNull(session.getSubprotocol());
        assertNull(session.getHeader("X-Token"));
        session.setAttribute("user", "alice");
        assertEquals("alice", session.<String>getAttribute("user"));
        session.setAttribute("user", null);
        assertNull(session.getAttribute("user"));
        assertTrue(session.isOpen());
    }
}
