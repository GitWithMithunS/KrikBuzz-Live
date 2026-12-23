package com.krickbuzz.backend.leaderboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.leaderboard.service.LeaderboardService;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.prediction.service.PredictionService;
import org.junit.jupiter.api.Test;

class LeaderboardServiceTest {
    /** Confirms point, time-reached, and user-ID ordering is deterministic. */
    @Test
    void ranksByPointsThenEarliestTimeThenUserId() {
        MatchService matches = mock(MatchService.class);
        PredictionService predictions = mock(PredictionService.class);
        AuthService auth = mock(AuthService.class);
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID third = UUID.fromString("00000000-0000-0000-0000-000000000003");
        Instant early = Instant.parse("2026-01-01T00:00:00Z");
        Instant late = early.plusSeconds(1);
        when(matches.highWater("demo")).thenReturn(20L);
        when(predictions.scoreRows("demo")).thenReturn(List.of(
                new PredictionService.ScoreRow(third, 10, late),
                new PredictionService.ScoreRow(second, 10, early),
                new PredictionService.ScoreRow(first, 10, early)));
        when(auth.displayNames(java.util.Set.of(first, second, third)))
                .thenReturn(Map.of(first, "First", second, "Second", third, "Third"));
        var entries = new LeaderboardService(matches, predictions, auth).leaderboard("demo").entries();
        assertEquals(List.of(first, second, third), entries.stream().map(entry -> entry.userId()).toList());
        assertEquals(List.of(1, 2, 3), entries.stream().map(entry -> entry.rank()).toList());
        assertEquals("First", entries.getFirst().name());
    }
}
