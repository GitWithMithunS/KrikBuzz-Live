package com.krickbuzz.backend.leaderboard.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.leaderboard.dto.LeaderboardEntry;
import com.krickbuzz.backend.leaderboard.dto.LeaderboardResponse;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.prediction.service.PredictionService;
import org.springframework.stereotype.Service;

/** Ranks fans from persisted prediction outcomes across match cycles. */
@Service
public class LeaderboardService {
    private final MatchService matches;
    private final PredictionService predictions;
    private final AuthService auth;

    public LeaderboardService(MatchService matches, PredictionService predictions, AuthService auth) {
        this.matches = matches; this.predictions = predictions; this.auth = auth;
    }

    /** Orders points descending, time reached ascending, then user ID. */
    public LeaderboardResponse leaderboard(String matchId) {
        matches.highWater(matchId);
        var rows = new ArrayList<>(predictions.scoreRows(matchId));
        rows.sort(Comparator.comparingLong(PredictionService.ScoreRow::points).reversed()
                .thenComparing(PredictionService.ScoreRow::reachedAt)
                .thenComparing(row -> row.userId().toString()));
        Set<UUID> ids = rows.stream().map(PredictionService.ScoreRow::userId).collect(Collectors.toSet());
        Map<UUID, String> names = auth.displayNames(ids);
        var entries = new ArrayList<LeaderboardEntry>();
        for (int index = 0; index < rows.size(); index++) {
            var row = rows.get(index);
            entries.add(new LeaderboardEntry(row.userId(), names.getOrDefault(row.userId(), "Fan"),
                    row.points(), index + 1));
        }
        return new LeaderboardResponse(entries);
    }
}
