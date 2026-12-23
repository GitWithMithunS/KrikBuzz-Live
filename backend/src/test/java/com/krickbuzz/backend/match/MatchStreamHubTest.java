package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.match.websocket.MatchStreamHub;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

class MatchStreamHubTest {
    @Test
    void commitDuringReplayIsDeliveredOnceAfterHistory() throws Exception {
        MatchService matches = mock(MatchService.class);
        WebSocketSession session = mock(WebSocketSession.class);
        AtomicBoolean open = new AtomicBoolean(true);
        ArrayBlockingQueue<Long> received = new ArrayBlockingQueue<>(4);
        CountDownLatch replayStarted = new CountDownLatch(1);
        CountDownLatch allowReplay = new CountDownLatch(1);
        ObjectMapper json = new ObjectMapper();
        when(session.getId()).thenReturn("client-1");
        when(session.isOpen()).thenAnswer(invocation -> open.get());
        doAnswer(invocation -> {
            Object frame = invocation.getArgument(0);
            if (frame instanceof TextMessage text)
                received.add(json.readTree(text.getPayload()).get("seq").asLong());
            return null;
        }).when(session).sendMessage(any());
        doAnswer(invocation -> { open.set(false); return null; }).when(session).close(any());
        when(matches.highWater("demo")).thenReturn(2L, 3L, 3L);
        when(matches.ballRange(eq("demo"), eq(0L), eq(2L), anyInt())).thenAnswer(invocation -> {
            replayStarted.countDown();
            assertTrue(allowReplay.await(5, TimeUnit.SECONDS));
            return List.of(ball(1), ball(2));
        });
        when(matches.ballRange(eq("demo"), eq(2L), eq(3L), anyInt())).thenReturn(List.of(ball(3)));

        MatchStreamHub hub = new MatchStreamHub(matches, json, new SimpleMeterRegistry(), 256, 2000, 30000, 10000);
        try {
            hub.register(session, "demo", 0);
            assertTrue(replayStarted.await(5, TimeUnit.SECONDS));
            hub.onBall(new MatchService.BallCommitted("demo", 3));
            hub.onBall(new MatchService.BallCommitted("demo", 3));
            allowReplay.countDown();
            assertEquals(1L, received.poll(5, TimeUnit.SECONDS));
            assertEquals(2L, received.poll(5, TimeUnit.SECONDS));
            assertEquals(3L, received.poll(5, TimeUnit.SECONDS));
            assertNull(received.poll(200, TimeUnit.MILLISECONDS));
        } finally {
            allowReplay.countDown();
            hub.shutdown();
        }
    }

    @Test
    void slowReceiverIsDisconnectedWithoutBlockingCommitNotification() throws Exception {
        MatchService matches = mock(MatchService.class);
        WebSocketSession session = mock(WebSocketSession.class);
        AtomicBoolean open = new AtomicBoolean(true);
        CountDownLatch sent = new CountDownLatch(1);
        when(session.getId()).thenReturn("slow-client");
        when(session.isOpen()).thenAnswer(invocation -> open.get());
        doAnswer(invocation -> {
            Thread.sleep(60);
            sent.countDown();
            return null;
        }).when(session).sendMessage(any());
        doAnswer(invocation -> { open.set(false); return null; }).when(session).close(any());
        when(matches.highWater("demo")).thenReturn(1L);
        when(matches.ballRange(eq("demo"), eq(0L), eq(1L), anyInt())).thenReturn(List.of(ball(1)));
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        MatchStreamHub hub = new MatchStreamHub(matches, new ObjectMapper(), registry, 256, 10, 30000, 10000);
        try {
            hub.register(session, "demo", 0);
            assertTrue(sent.await(5, TimeUnit.SECONDS));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (registry.counter("match.websocket.slow.consumers").count() == 0 && System.nanoTime() < deadline)
                Thread.sleep(10);
            assertEquals(1, registry.counter("match.websocket.slow.consumers").count());
            verify(session, timeout(5000)).close(any());
        } finally {
            hub.shutdown();
        }
    }

    @Test
    void idleClientWithoutPongIsClosed() throws Exception {
        MatchService matches = mock(MatchService.class);
        WebSocketSession session = mock(WebSocketSession.class);
        AtomicBoolean open = new AtomicBoolean(true);
        when(session.getId()).thenReturn("idle-client");
        when(session.isOpen()).thenAnswer(invocation -> open.get());
        doAnswer(invocation -> { open.set(false); return null; }).when(session).close(any());
        when(matches.highWater("demo")).thenReturn(0L);
        MatchStreamHub hub = new MatchStreamHub(matches, new ObjectMapper(), new SimpleMeterRegistry(),
                256, 2000, 20, 10);
        try {
            hub.register(session, "demo", 0);
            verify(session, timeout(2000).atLeastOnce()).sendMessage(isA(PingMessage.class));
            verify(session, timeout(2000)).close(any());
        } finally {
            hub.shutdown();
        }
    }

    private Map<String, Object> ball(long seq) {
        return Map.of("seq", seq, "type", "ball", "occurredAt", Instant.now().toString());
    }
}
