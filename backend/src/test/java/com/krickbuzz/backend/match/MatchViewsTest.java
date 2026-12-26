package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.dto.MatchViews;
import com.krickbuzz.backend.match.entity.MatchInnings;
import com.krickbuzz.backend.match.entity.MatchPlayer;
import com.krickbuzz.backend.match.entity.PlayerMatchSummary;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchViewsTest {
    /** Formats averages from stored wickets and dismissals, and CRR from legal balls. */
    @Test
    void formatsMatchRates() {
        MatchPlayer player = new MatchPlayer("demo", 1, "A", "Player 1", 1);
        player.setId(1L);
        PlayerMatchSummary totals = new PlayerMatchSummary("demo", 1, 1);
        totals.setBattingRuns(24);
        totals.setRunsConceded(30);
        Map<String, Object> notOut = MatchViews.player(player, totals, null);
        assertEquals("—", notOut.get("battingAverage"));
        assertEquals("—", notOut.get("bowlingAverage"));

        totals.setDismissed(true);
        totals.setWickets(2);
        Map<String, Object> dismissed = MatchViews.player(player, totals, null);
        assertEquals("24.00", dismissed.get("battingAverage"));
        assertEquals("15.00", dismissed.get("bowlingAverage"));

        MatchInnings innings = new MatchInnings("demo", 1, 1, "A", "B", null);
        innings.setRuns(20);
        innings.setLegalBalls(3);
        assertEquals("40.00", MatchViews.innings(innings).get("runRate"));
    }
}
