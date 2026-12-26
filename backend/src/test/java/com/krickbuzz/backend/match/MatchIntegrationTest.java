package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.service.MatchService;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-jwt-secret-32-bytes-minimum-123456",
        "match.simulator.enabled=false",
        "ai.commentary.enabled=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/krickbuzz_phase3_test?createDatabaseIfNotExist=true"
})
@AutoConfigureMockMvc
class MatchIntegrationTest {
    @Autowired MatchService matches;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;

    /** Confirms an ADMIN request commits a ball through the manual control. */
    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanSimulateOneBall() throws Exception {
        long before = db.query("SELECT last_seq FROM match_state WHERE id='demo'", rs -> rs.next() ? rs.getLong(1) : 0L);
        mvc.perform(post("/api/matches/demo/simulate")).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.accepted").value(true));
        long after = db.queryForObject("SELECT last_seq FROM match_state WHERE id='demo'", Long.class);
        assertEquals(before + 1, after);
        mvc.perform(post("/api/matches/missing/simulate")).andExpect(status().isNotFound());
    }

    @Test
    void publicEndpointsValidateAndReturnCommittedBall() throws Exception {
        Map<String, Object> ball = matches.tick();
        long seq = ((Number) ball.get("seq")).longValue();
        mvc.perform(get("/api/matches")).andExpect(status().isOk())
                .andExpect(jsonPath("$.matches[0].id").value("demo"));
        mvc.perform(get("/api/matches/demo/balls").param("since", Long.toString(seq - 1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balls[0].seq").value(seq));
        mvc.perform(get("/api/matches/demo/cycles")).andExpect(status().isOk());
        mvc.perform(get("/api/matches/missing/balls")).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/demo/balls").param("since", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches/demo/balls").param("since", "abc")).andExpect(status().isBadRequest());
    }

    @Test
    void persistsOrderedSequenceAndPlayerTotals() {
        long before = db.query("SELECT last_seq FROM match_state WHERE id='demo'", rs -> rs.next() ? rs.getLong(1) : 0L);
        Map<String, Object> first = matches.tick();
        Map<String, Object> second = matches.tick();
        assertEquals(before + 1, ((Number) first.get("seq")).longValue());
        assertEquals(before + 2, ((Number) second.get("seq")).longValue());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> balls = (List<Map<String, Object>>) matches.balls("demo", before).get("balls");
        assertEquals(2, balls.size());
        assertTrue(((Number) balls.get(0).get("seq")).longValue() < ((Number) balls.get(1).get("seq")).longValue());
        int count = db.queryForObject("SELECT COUNT(*) FROM deliveries WHERE match_id='demo' AND seq>?", Integer.class, before);
        assertEquals(2, count);
        assertFalse(((List<?>) matches.matches().get("matches")).isEmpty());
    }

    /** Exposes the same persisted player totals while the current cycle is still running. */
    @Test
    void liveScorecardTracksCommittedBalls() throws Exception {
        Map<String, Object> ball = matches.tick();
        int cycle = ((Number) ball.get("cycle")).intValue();
        Map<String, Object> card = matches.scorecard("demo", cycle);
        assertEquals(22, ((List<?>) card.get("players")).size());
        assertFalse(((List<?>) card.get("innings")).isEmpty());
        mvc.perform(get("/api/matches/demo/cycles/{cycle}/scorecard", cycle))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cycle").value(cycle))
                .andExpect(jsonPath("$.players.length()").value(22))
                .andExpect(jsonPath("$.players[0].strikeRate").isString())
                .andExpect(jsonPath("$.players[0].battingAverage").isString())
                .andExpect(jsonPath("$.players[0].bowlingAverage").isString())
                .andExpect(jsonPath("$.innings[0].runRate").isString());
        int scorecardRuns = ((List<Map<String, Object>>) card.get("players")).stream()
                .mapToInt(player -> ((Number) player.get("runs")).intValue()).sum();
        int persistedRuns = db.queryForObject("SELECT COALESCE(SUM(batting_runs),0) FROM player_match_summaries WHERE match_id='demo' AND cycle=?",
                Integer.class, cycle);
        assertEquals(persistedRuns, scorecardRuns);
        mvc.perform(get("/api/matches/demo/cycles/999999/scorecard")).andExpect(status().isNotFound());
    }

    @Test
    void completedCycleRetainsHistoryAndAlternatesFormat() {
        matches.tick();
        int startCycle = db.queryForObject("SELECT current_cycle FROM match_state WHERE id='demo'", Integer.class);
        String startFormat = db.queryForObject("SELECT format FROM match_cycles WHERE match_id='demo' AND cycle=?", String.class, startCycle);
        for (int i = 0; i < 750; i++) {
            int status = db.queryForObject("SELECT COUNT(*) FROM match_cycles WHERE match_id='demo' AND cycle=? AND status='COMPLETE'",
                    Integer.class, startCycle);
            if (status == 1) break;
            matches.tick();
        }
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM match_cycles WHERE match_id='demo' AND cycle=? AND status='COMPLETE'",
                Integer.class, startCycle));
        Map<String, Object> summary = matches.summary("demo", startCycle);
        assertEquals(22, ((List<?>) summary.get("players")).size());
        assertNotNull(summary.get("result"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> playerRows = (List<Map<String, Object>>) summary.get("players");
        List<Map<String, Object>> dismissed = playerRows.stream().filter(player -> Boolean.TRUE.equals(player.get("dismissed"))).toList();
        assertFalse(dismissed.isEmpty());
        for (Map<String, Object> player : dismissed) {
            assertInstanceOf(Map.class, player.get("dismissal"));
            Map<?, ?> dismissal = (Map<?, ?>) player.get("dismissal");
            assertNotNull(dismissal.get("bowler"));
            if ("CAUGHT".equals(dismissal.get("kind"))) assertNotNull(dismissal.get("fielder"));
        }
        int inningsRuns = db.queryForObject("SELECT COALESCE(SUM(runs),0) FROM innings WHERE match_id='demo' AND cycle=?",
                Integer.class, startCycle);
        int deliveryRuns = db.queryForObject("SELECT COALESCE(SUM(total_runs),0) FROM deliveries WHERE match_id='demo' AND cycle=?",
                Integer.class, startCycle);
        assertEquals(inningsRuns, deliveryRuns);
        int batterRuns = db.queryForObject("SELECT COALESCE(SUM(batting_runs),0) FROM player_match_summaries WHERE match_id='demo' AND cycle=?",
                Integer.class, startCycle);
        int recordedBatterRuns = db.queryForObject("SELECT COALESCE(SUM(batter_runs),0) FROM deliveries WHERE match_id='demo' AND cycle=?",
                Integer.class, startCycle);
        assertEquals(recordedBatterRuns, batterRuns);
        int summaryWickets = db.queryForObject("SELECT COALESCE(SUM(wickets),0) FROM player_match_summaries WHERE match_id='demo' AND cycle=?",
                Integer.class, startCycle);
        int creditedWickets = db.queryForObject("SELECT COUNT(*) FROM deliveries WHERE match_id='demo' AND cycle=? AND wicket_kind IN ('BOWLED','CAUGHT','LBW','STUMPED')",
                Integer.class, startCycle);
        assertEquals(creditedWickets, summaryWickets);
        matches.tick();
        int nextCycle = db.queryForObject("SELECT current_cycle FROM match_state WHERE id='demo'", Integer.class);
        assertEquals(startCycle + 1, nextCycle);
        String nextFormat = db.queryForObject("SELECT format FROM match_cycles WHERE match_id='demo' AND cycle=?", String.class, nextCycle);
        assertNotEquals(startFormat, nextFormat);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM match_cycles WHERE match_id='demo' AND cycle=? AND status='COMPLETE'",
                Integer.class, startCycle));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cycles = (List<Map<String, Object>>) matches.cycles("demo").get("cycles");
        assertEquals(nextCycle, ((Number) cycles.getFirst().get("cycle")).intValue());
        assertEquals(startCycle, ((Number) cycles.get(1).get("cycle")).intValue());
        assertTrue(Duration.between(Instant.parse((String) cycles.get(1).get("completedAt")), Instant.now())
                .abs().compareTo(Duration.ofSeconds(30)) < 0);
    }
}
