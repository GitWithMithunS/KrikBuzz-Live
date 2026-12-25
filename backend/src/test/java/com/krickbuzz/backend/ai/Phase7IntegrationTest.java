package com.krickbuzz.backend.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import com.krickbuzz.backend.ai.service.AiRouter;
import com.krickbuzz.backend.ai.service.CommentaryCoordinator;
import com.krickbuzz.backend.ai.service.CommentaryStore;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.TestFanFactory;
import com.krickbuzz.backend.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.krickbuzz.backend.auth.service.AuthService;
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
        "prediction.reconcile.period-ms=600000",
        "ai.commentary.enabled=true",
        "ai.commentary.scan-ms=500",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_phase7_test?createDatabaseIfNotExist=true"
})
@AutoConfigureMockMvc
class Phase7IntegrationTest {
    @Autowired MatchService matches;
    @Autowired CommentaryStore commentary;
    @Autowired CommentaryCoordinator coordinator;
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Value("${local.server.port}") int port;
    @MockitoBean AiRouter router;

    /** Checks persisted fallback, socket replay, deduplication and authenticated grounded Q&A. */
    @Test void commentaryAndAskStayGroundedDuringOutage() throws Exception {
        when(router.complete(any(AiRequest.class))).thenThrow(new AiUnavailableException("fake provider outage"));
        matches.tick();
        long before = commentary.highWater("demo");
        long ballSeq = matches.highWater("demo") + 1;
        try (HttpClient client = HttpClient.newHttpClient()) {
            CommentaryListener live = new CommentaryListener(json, ballSeq);
            WebSocket socket = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(uri(before), live).get(10, TimeUnit.SECONDS);
            try {
                matches.tick();
                long eventSeq = live.target.get(20, TimeUnit.SECONDS);
                assertEquals("TEMPLATE", live.source);
                assertTrue(eventSeq > before);
                mvc.perform(get("/api/matches/demo/commentary").param("since", String.valueOf(eventSeq - 1)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.commentary[0].seq").value(ballSeq))
                        .andExpect(jsonPath("$.commentary[0].source").value("TEMPLATE"));
                coordinator.scan(); coordinator.scan();
                assertEquals(eventSeq, commentary.forBall("demo", ballSeq).eventSeq());
                CommentaryListener replay = new CommentaryListener(json, ballSeq);
                WebSocket again = client.newWebSocketBuilder().buildAsync(uri(eventSeq - 1), replay)
                        .get(10, TimeUnit.SECONDS);
                try { assertEquals(eventSeq, replay.target.get(10, TimeUnit.SECONDS)); }
                finally { again.abort(); }
            } finally { socket.abort(); }
        }

        AuthResponse fan = TestFanFactory.create("ask-", auth, users, passwords);
        mvc.perform(post("/api/matches/demo/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the score?\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/demo/ask").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the score?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").isNotEmpty());
        mvc.perform(post("/api/matches/demo/ask").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the weather?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").isNotEmpty());
    }

    /** Formats the completion-order socket URL. */
    private URI uri(long since) {
        return URI.create("ws://127.0.0.1:" + port + "/ws/commentary?matchId=demo&since=" + since);
    }

    private static final class CommentaryListener implements WebSocket.Listener {
        private final ObjectMapper json;
        private final long expectedBall;
        private final CompletableFuture<Long> target = new CompletableFuture<>();
        private volatile String source;
        private CommentaryListener(ObjectMapper json, long expectedBall) {
            this.json = json; this.expectedBall = expectedBall;
        }
        /** Requests the first available frame. */
        @Override public void onOpen(WebSocket socket) { socket.request(1); }
        /** Captures the target delivery even if older jobs complete first. */
        @Override public java.util.concurrent.CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            try {
                var event = json.readTree(data.toString());
                if (event.get("seq").asLong() == expectedBall) {
                    source = event.get("source").asText();
                    target.complete(event.get("eventSeq").asLong());
                }
            } catch (Exception error) { target.completeExceptionally(error); }
            socket.request(1);
            return null;
        }
    }
}
