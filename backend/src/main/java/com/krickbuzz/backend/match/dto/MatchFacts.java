package com.krickbuzz.backend.match.dto;

import java.util.List;
import java.util.Map;

/** Database-owned facts supplied to match question answering. */
public record MatchFacts(String matchId, int cycle, String format, String status, String result,
                         String teamA, String teamB, List<Map<String, Object>> innings,
                         List<Map<String, Object>> players, List<Map<String, Object>> recentBalls) {
    /** Keeps older callers able to provide a facts snapshot without recent deliveries. */
    public MatchFacts(String matchId, int cycle, String format, String status, String result,
                      String teamA, String teamB, List<Map<String, Object>> innings,
                      List<Map<String, Object>> players) {
        this(matchId, cycle, format, status, result, teamA, teamB, innings, players, List.of());
    }
}
