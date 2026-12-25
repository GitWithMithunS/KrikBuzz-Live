package com.krickbuzz.backend.match.dto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import com.krickbuzz.backend.match.entity.MatchCycle;
import com.krickbuzz.backend.match.entity.MatchDelivery;
import com.krickbuzz.backend.match.entity.MatchInnings;
import com.krickbuzz.backend.match.entity.MatchPlayer;
import com.krickbuzz.backend.match.entity.PlayerMatchSummary;

/** Maps persisted match entities to the established REST and WebSocket fields. */
public final class MatchViews {
    private MatchViews() {}

    /** Formats legal deliveries as cricket overs. */
    private static String overs(int legalBalls) { return legalBalls / 6 + "." + legalBalls % 6; }

    /** Formats a display rate from persisted numerator and denominator. */
    private static String rate(int numerator, int denominator, int multiplier) {
        return denominator == 0 ? "0.00" : String.format(Locale.ROOT, "%.2f", numerator * (double) multiplier / denominator);
    }

    /** Builds the public card for the current match cycle. */
    public static Map<String, Object> current(MatchCycle cycle, MatchInnings innings) {
        return Map.of("id", cycle.getMatchId(), "cycle", cycle.getCycle(), "format", cycle.getFormat(),
                "status", cycle.getStatus(), "teams", List.of(cycle.getTeamA(), cycle.getTeamB()),
                "innings", innings.getNumber(), "score", Map.of("runs", innings.getRuns(),
                        "wickets", innings.getWickets(), "legalBalls", innings.getLegalBalls(),
                        "overs", overs(innings.getLegalBalls())));
    }

    /** Builds the committed ball payload shared by REST and WebSocket. */
    public static Map<String, Object> ball(MatchDelivery delivery) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", "ball"); result.put("matchId", delivery.getMatchId());
        result.put("cycle", delivery.getCycle()); result.put("seq", delivery.getSeq());
        result.put("innings", delivery.getInningsNumber()); result.put("deliveryIndex", delivery.getDeliveryIndex());
        result.put("strikerId", delivery.getStrikerId()); result.put("nonStrikerId", delivery.getNonStrikerId());
        result.put("bowlerId", delivery.getBowlerId()); result.put("fielderId", delivery.getFielderId());
        result.put("wicketKind", delivery.getWicketKind()); result.put("over", delivery.getOverNumber());
        result.put("ball", delivery.getBallNumber()); result.put("batterRuns", delivery.getBatterRuns());
        result.put("extras", Map.of("wide", delivery.getWide(), "noBall", delivery.getNoBall(),
                "bye", delivery.getBye(), "legBye", delivery.getLegBye(), "penalty", delivery.getPenalty()));
        result.put("totalRuns", delivery.getTotalRuns()); result.put("legalDelivery", delivery.isLegalDelivery());
        result.put("wicket", delivery.isWicket());
        result.put("score", Map.of("runs", delivery.getScoreRuns(), "wickets", delivery.getScoreWickets(),
                "legalBalls", delivery.getScoreLegalBalls(), "overs", overs(delivery.getScoreLegalBalls())));
        result.put("occurredAt", delivery.getOccurredAt().toInstant().toString());
        return result;
    }

    /** Builds one entry in the preserved cycle list. */
    public static Map<String, Object> cycle(MatchCycle cycle) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("cycle", cycle.getCycle()); item.put("format", cycle.getFormat());
        item.put("status", cycle.getStatus()); item.put("result", cycle.getResultText());
        item.put("completedAt", cycle.getCompletedAt() == null ? null : cycle.getCompletedAt().toInstant().toString());
        return item;
    }

    /** Builds one player's historical batting, bowling, and fielding totals. */
    public static Map<String, Object> player(MatchPlayer player, PlayerMatchSummary summary) {
        return Map.ofEntries(Map.entry("id", player.getId()), Map.entry("team", player.getTeam()),
                Map.entry("name", player.getDisplayName()), Map.entry("runs", summary.getBattingRuns()),
                Map.entry("ballsFaced", summary.getBallsFaced()), Map.entry("fours", summary.getFours()),
                Map.entry("sixes", summary.getSixes()), Map.entry("dismissed", summary.isDismissed()),
                Map.entry("strikeRate", rate(summary.getBattingRuns(), summary.getBallsFaced(), 100)),
                Map.entry("bowlingLegalBalls", summary.getBowlingLegalBalls()),
                Map.entry("bowlingOvers", overs(summary.getBowlingLegalBalls())),
                Map.entry("runsConceded", summary.getRunsConceded()), Map.entry("wickets", summary.getWickets()),
                Map.entry("economy", rate(summary.getRunsConceded(), summary.getBowlingLegalBalls(), 6)),
                Map.entry("wides", summary.getWides()), Map.entry("noBalls", summary.getNoBalls()),
                Map.entry("catches", summary.getCatches()), Map.entry("runOuts", summary.getRunOuts()));
    }

    /** Builds one completed innings score entry. */
    public static Map<String, Object> innings(MatchInnings innings) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("number", innings.getNumber()); item.put("battingTeam", innings.getBattingTeam());
        item.put("runs", innings.getRuns()); item.put("wickets", innings.getWickets());
        item.put("legalBalls", innings.getLegalBalls()); item.put("overs", overs(innings.getLegalBalls()));
        item.put("target", innings.getTargetRuns());
        return item;
    }
}
