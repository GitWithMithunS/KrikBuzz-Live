package com.krickbuzz.backend.prediction;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.TestFanFactory;
import com.krickbuzz.backend.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.leaderboard.service.LeaderboardService;
import com.krickbuzz.backend.prediction.dto.PredictionRequest;
import com.krickbuzz.backend.prediction.entity.Prediction;
import com.krickbuzz.backend.prediction.repository.PredictionRepository;
import com.krickbuzz.backend.prediction.service.PredictionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456",
        "match.simulator.enabled=false",
        "ai.commentary.enabled=false",
        "prediction.reconcile.period-ms=600000",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_phase5_test?createDatabaseIfNotExist=true"
})
@AutoConfigureMockMvc
class PredictionIntegrationTest {
    @Autowired MatchService matches;
    @Autowired PredictionService predictions;
    @Autowired PredictionRepository stored;
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired MockMvc mvc;
    @Autowired LeaderboardService leaderboards;

    record Target(int cycle, int innings, int over, String format) {}

    /** Checks HTTP validation, over locking, async settlement, and ranking. */
    @Test
    void submissionLocksOnFirstBallAndScoresAfterOverCompletion() throws Exception {
        Target target = futureTarget();
        AuthResponse fan = fan();
        String body = "{\"innings\":" + target.innings() + ",\"over\":" + target.over() + ",\"bucket\":\"0-5\"}";
        mvc.perform(post("/api/matches/demo/predictions").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/missing/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/missing/leaderboard")).andExpect(status().isNotFound());
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.prediction.status").value("OPEN"));
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("PREDICTION_EXISTS"));
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body.replace("0-5", "12+")))
                .andExpect(status().isBadRequest());
        String outside = "{\"innings\":" + target.innings() + ",\"over\":"
                + ("T20".equals(target.format()) ? 20 : 50) + ",\"bucket\":\"0-5\"}";
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(outside))
                .andExpect(status().isBadRequest());

        Prediction prediction = stored.findAllByMatchId("demo").stream()
                .filter(p -> fan.user().id().equals(p.getUserId()) && p.getCycle() == target.cycle())
                .findFirst().orElseThrow();
        AuthResponse middleFan = fan();
        AuthResponse highFan = fan();
        var middle = predictions.submit("demo", middleFan.user().id(),
                new PredictionRequest(target.innings(), target.over(), "6-10")).prediction().id();
        var high = predictions.submit("demo", highFan.user().id(),
                new PredictionRequest(target.innings(), target.over(), "11+")).prediction().id();
        for (int i = 0; i < 20 && !matches.overStarted("demo", target.cycle(), target.innings(), target.over()); i++)
            matches.tick();
        assertTrue(matches.overStarted("demo", target.cycle(), target.innings(), target.over()));
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", "Bearer " + fan.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("PREDICTION_LOCKED"));
        assertEquals("OPEN", stored.findById(prediction.getId()).orElseThrow().getStatus());

        for (int i = 0; i < 20 && !"COMPLETE".equals(matches.overOutcome("demo", target.cycle(), target.innings(), target.over()).status()); i++)
            matches.tick();
        var outcome = matches.overOutcome("demo", target.cycle(), target.innings(), target.over());
        assertEquals("COMPLETE", outcome.status());
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (!"SCORED".equals(stored.findById(prediction.getId()).orElseThrow().getStatus()) && Instant.now().isBefore(deadline))
            Thread.sleep(20);
        Prediction scored = stored.findById(prediction.getId()).orElseThrow();
        assertEquals("SCORED", scored.getStatus());
        int expected = com.krickbuzz.backend.prediction.domain.PredictionScoring.points("0-5",
                com.krickbuzz.backend.prediction.domain.PredictionScoring.bucketFor(outcome.runs()));
        assertEquals(expected, scored.getPoints());
        String actualBucket = com.krickbuzz.backend.prediction.domain.PredictionScoring.bucketFor(outcome.runs());
        int middlePoints = com.krickbuzz.backend.prediction.domain.PredictionScoring.points("6-10", actualBucket);
        int highPoints = com.krickbuzz.backend.prediction.domain.PredictionScoring.points("11+", actualBucket);
        assertEquals(middlePoints, stored.findById(middle).orElseThrow().getPoints());
        assertEquals(highPoints, stored.findById(high).orElseThrow().getPoints());
        mvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entries").isArray());
        var ranked = leaderboards.leaderboard("demo").entries().stream()
                .filter(entry -> entry.userId().equals(fan.user().id())).findFirst().orElseThrow();
        assertEquals(expected, ranked.points());
        assertEquals(middlePoints, leaderboards.leaderboard("demo").entries().stream()
                .filter(entry -> entry.userId().equals(middleFan.user().id())).findFirst().orElseThrow().points());
        assertEquals(highPoints, leaderboards.leaderboard("demo").entries().stream()
                .filter(entry -> entry.userId().equals(highFan.user().id())).findFirst().orElseThrow().points());
        predictions.reconcileOpen();
        assertEquals(expected, stored.findById(prediction.getId()).orElseThrow().getPoints());
    }

    /** Confirms the match-state lock and database uniqueness serialize duplicate writes. */
    @Test
    void concurrentSubmissionsAcceptOnlyOnePrediction() throws Exception {
        Target target = futureTarget();
        AuthResponse fan = fan();
        var request = new PredictionRequest(target.innings(), target.over(), "6-10");
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger duplicates = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var tasks = List.of(0, 1).stream().map(ignored -> executor.submit(() -> {
                start.await();
                try {
                    predictions.submit("demo", fan.user().id(), request);
                    accepted.incrementAndGet();
                } catch (PredictionService.DuplicatePrediction expected) {
                    duplicates.incrementAndGet();
                }
                return null;
            })).toList();
            start.countDown();
            for (var task : tasks) task.get(10, TimeUnit.SECONDS);
        }
        assertEquals(1, accepted.get());
        assertEquals(1, duplicates.get());
    }

    /** Picks the next unstarted over even when earlier test runs advanced the demo. */
    @SuppressWarnings("unchecked")
    private Target futureTarget() {
        for (int i = 0; i < 800; i++) {
            matches.tick();
            var cards = (List<Map<String, Object>>) matches.matches().get("matches");
            Map<String, Object> card = cards.getFirst();
            int legalBalls = ((Number) ((Map<String, Object>) card.get("score")).get("legalBalls")).intValue();
            int nextOver = legalBalls / 6 + 1;
            int maxOvers = "T20".equals(card.get("format")) ? 20 : 50;
            int wickets = ((Number) ((Map<String, Object>) card.get("score")).get("wickets")).intValue();
            if (((Number) card.get("innings")).intValue() == 1 && wickets < 8
                    && nextOver < maxOvers && "LIVE".equals(card.get("status")))
                return new Target(((Number) card.get("cycle")).intValue(),
                        ((Number) card.get("innings")).intValue(), nextOver, (String) card.get("format"));
        }
        throw new AssertionError("No future over available");
    }

    /** Creates a unique FAN account using the actual auth service. */
    private AuthResponse fan() {
        return TestFanFactory.create("phase5-", auth, users, passwords);
    }
}
