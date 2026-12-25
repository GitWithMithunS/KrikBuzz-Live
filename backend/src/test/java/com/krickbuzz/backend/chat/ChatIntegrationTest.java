package com.krickbuzz.backend.chat;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import com.krickbuzz.backend.ai.service.AiServices;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.TestFanFactory;
import com.krickbuzz.backend.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.chat.service.ChatService;
import com.krickbuzz.backend.match.service.MatchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456",
        "match.simulator.enabled=false",
        "ai.commentary.enabled=false",
        "prediction.reconcile.period-ms=600000",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_phase6_test?createDatabaseIfNotExist=true"
})
@AutoConfigureMockMvc
class ChatIntegrationTest {
    @Autowired MatchService matches;
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired ChatService chat;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Value("${local.server.port}") int port;
    @MockitoBean AiServices ai;

    /** Verifies auth, moderation failures, persistence, and ordered socket replay. */
    @Test
    void moderationAndLiveDelivery() throws Exception {
        matches.tick();
        AuthResponse fan = fan();
        long before = chat.highWater("demo");
        String route = "/api/matches/demo/chat";
        mvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/missing/chat").header("Authorization", bearer(fan))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post(route).header("Authorization", bearer(fan))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest());
        when(ai.moderate(anyString())).thenReturn(AiServices.Moderation.REJECT);
        mvc.perform(post(route).header("Authorization", bearer(fan))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"blocked\"}"))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(before, chat.highWater("demo"));
        when(ai.moderate(anyString())).thenThrow(new AiUnavailableException("Moderation unavailable"));
        mvc.perform(post(route).header("Authorization", bearer(fan))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"uncertain\"}"))
                .andExpect(status().isServiceUnavailable());
        assertEquals(before, chat.highWater("demo"));

        doReturn(AiServices.Moderation.ALLOW).when(ai).moderate(anyString());
        try (HttpClient client = HttpClient.newHttpClient()) {
            ChatListener listener = new ChatListener(json);
            WebSocket socket = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/chat?matchId=demo&since=" + before), listener)
                    .get(10, TimeUnit.SECONDS);
            try {
                mvc.perform(post(route).header("Authorization", bearer(fan))
                                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\" hello fans \"}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.message.text").value("hello fans"))
                        .andExpect(jsonPath("$.message.user.name").value(fan.user().name()));
                assertEquals(before + 1, listener.next.get(10, TimeUnit.SECONDS));
                assertEquals(before + 1, chat.highWater("demo"));
            } finally { socket.abort(); }
            ChatListener replay = new ChatListener(json);
            WebSocket reconnected = client.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/chat?matchId=demo&since=" + before), replay)
                    .get(10, TimeUnit.SECONDS);
            try { assertEquals(before + 1, replay.next.get(10, TimeUnit.SECONDS)); }
            finally { reconnected.abort(); }
        }
    }

    /** Confirms simultaneous accepted posts cannot exceed five in ten seconds. */
    @Test
    void concurrentRateLimit() throws Exception {
        matches.tick();
        AuthResponse fan = fan();
        when(ai.moderate(anyString())).thenReturn(AiServices.Moderation.ALLOW);
        int requests = 8;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger limited = new AtomicInteger();
        try (var workers = Executors.newFixedThreadPool(requests)) {
            var futures = java.util.stream.IntStream.range(0, requests).mapToObj(i -> workers.submit(() -> {
                ready.countDown(); go.await();
                int status = mvc.perform(post("/api/matches/demo/chat").header("Authorization", bearer(fan))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"post " + i + "\"}"))
                        .andReturn().getResponse().getStatus();
                if (status == 201) accepted.incrementAndGet();
                else if (status == 429) limited.incrementAndGet();
                else fail("Unexpected chat status " + status);
                return null;
            })).toList();
            assertTrue(ready.await(10, TimeUnit.SECONDS)); go.countDown();
            for (var future : futures) future.get(20, TimeUnit.SECONDS);
        }
        assertEquals(5, accepted.get());
        assertEquals(3, limited.get());
    }

    /** Creates a unique FAN for an independent rate-limit window. */
    private AuthResponse fan() {
        return TestFanFactory.create("chat-", auth, users, passwords);
    }
    /** Formats a signed authorization header without logging the token. */
    private String bearer(AuthResponse fan) { return "Bearer " + fan.token(); }

    private static final class ChatListener implements WebSocket.Listener {
        private final ObjectMapper json;
        private final CompletableFuture<Long> next = new CompletableFuture<>();
        private ChatListener(ObjectMapper json) { this.json = json; }
        /** Requests the first frame immediately after connection. */
        @Override public void onOpen(WebSocket socket) { socket.request(1); }
        /** Captures the committed chat sequence from the realtime envelope. */
        @Override public java.util.concurrent.CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            try { next.complete(json.readTree(data.toString()).get("message").get("seq").asLong()); }
            catch (Exception error) { next.completeExceptionally(error); }
            socket.request(1);
            return null;
        }
    }
}
