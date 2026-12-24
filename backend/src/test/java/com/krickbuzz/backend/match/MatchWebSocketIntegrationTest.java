package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.service.MatchService;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456",
        "match.simulator.enabled=false",
        "ai.commentary.enabled=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_phase4_test?createDatabaseIfNotExist=true"
})
class MatchWebSocketIntegrationTest {
    @Autowired MatchService matches;
    @Autowired ObjectMapper json;
    @Value("${local.server.port}") int port;

    @Test
    void fiftyClientsReceiveCommittedBallAndReconnectReplaysInOrder() throws Exception {
        matches.tick();
        long before = matches.highWater("demo");
        List<WebSocket> sockets = new ArrayList<>();
        List<BallListener> listeners = new ArrayList<>();
        HttpClient client = HttpClient.newHttpClient();
        try {
            List<CompletableFuture<WebSocket>> connecting = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                BallListener listener = new BallListener(json);
                listeners.add(listener);
                connecting.add(client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                        .buildAsync(uri("demo", before), listener));
            }
            for (CompletableFuture<WebSocket> connection : connecting)
                sockets.add(connection.get(15, TimeUnit.SECONDS));
            long began = System.nanoTime();
            Map<String, Object> committed = matches.tick();
            long expected = ((Number) committed.get("seq")).longValue();
            assertEquals(before + 1, expected);
            assertTrue(Duration.between(Instant.parse((String) committed.get("occurredAt")), Instant.now())
                    .abs().compareTo(Duration.ofSeconds(10)) < 0, "Delivery timestamp must reflect commit time");
            for (BallListener listener : listeners)
                assertEquals(expected, listener.next.get(10, TimeUnit.SECONDS));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - began);
            System.out.println("Phase 4 local 50-client commit-to-last-delivery latency: " + elapsedMs + " ms");

            BallListener reconnect = new BallListener(json);
            WebSocket replay = client.newWebSocketBuilder().buildAsync(uri("demo", before - 1), reconnect)
                    .get(10, TimeUnit.SECONDS);
            sockets.add(replay);
            assertEquals(before, reconnect.next.get(10, TimeUnit.SECONDS));
            assertEquals(expected, reconnect.following.get(10, TimeUnit.SECONDS));
        } finally {
            for (WebSocket socket : sockets) socket.abort();
            client.close();
        }
    }

    @Test
    void invalidHandshakeIsRejected() throws Exception {
        matches.tick();
        try (HttpClient client = HttpClient.newHttpClient()) {
            CompletionException invalid = assertThrows(CompletionException.class,
                    () -> client.newWebSocketBuilder().buildAsync(uri("demo", -1), new BallListener(json)).join());
            assertInstanceOf(WebSocketHandshakeException.class, invalid.getCause());
            assertEquals(400, ((WebSocketHandshakeException) invalid.getCause()).getResponse().statusCode());
            CompletionException omitted = assertThrows(CompletionException.class,
                    () -> client.newWebSocketBuilder().buildAsync(
                            URI.create("ws://127.0.0.1:" + port + "/ws?matchId=demo"), new BallListener(json)).join());
            assertInstanceOf(WebSocketHandshakeException.class, omitted.getCause());
            assertEquals(400, ((WebSocketHandshakeException) omitted.getCause()).getResponse().statusCode());
            CompletionException missing = assertThrows(CompletionException.class,
                    () -> client.newWebSocketBuilder().buildAsync(uri("missing", 0), new BallListener(json)).join());
            assertInstanceOf(WebSocketHandshakeException.class, missing.getCause());
            assertEquals(404, ((WebSocketHandshakeException) missing.getCause()).getResponse().statusCode());
        }
    }

    @Test
    void clientsCannotPublishTextToReadOnlyStream() throws Exception {
        matches.tick();
        HttpClient client = HttpClient.newHttpClient();
        WebSocket socket = null;
        try {
            BallListener listener = new BallListener(json);
            socket = client.newWebSocketBuilder().buildAsync(uri("demo", matches.highWater("demo")), listener)
                    .get(10, TimeUnit.SECONDS);
            socket.sendText("client message", true).get(5, TimeUnit.SECONDS);
            assertEquals(1008, listener.closeCode.get(5, TimeUnit.SECONDS));
        } finally {
            if (socket != null) socket.abort();
            client.close();
        }
    }

    private URI uri(String matchId, long since) {
        return URI.create("ws://127.0.0.1:" + port + "/ws?matchId=" + matchId + "&since=" + since);
    }

    private static final class BallListener implements WebSocket.Listener {
        private final ObjectMapper json;
        private final StringBuilder parts = new StringBuilder();
        private final CompletableFuture<Long> next = new CompletableFuture<>();
        private final CompletableFuture<Long> following = new CompletableFuture<>();
        private final CompletableFuture<Integer> closeCode = new CompletableFuture<>();

        private BallListener(ObjectMapper json) { this.json = json; }

        @Override
        public void onOpen(WebSocket socket) { socket.request(1); }

        @Override
        public java.util.concurrent.CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            parts.append(data);
            if (last) {
                try {
                    long seq = json.readTree(parts.toString()).get("seq").asLong();
                    if (!next.isDone()) next.complete(seq);
                    else following.complete(seq);
                } catch (Exception error) {
                    next.completeExceptionally(error);
                }
                parts.setLength(0);
            }
            socket.request(1);
            return null;
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
            closeCode.complete(statusCode);
            return null;
        }
    }
}
