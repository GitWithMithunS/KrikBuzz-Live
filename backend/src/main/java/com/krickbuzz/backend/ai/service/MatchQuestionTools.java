package com.krickbuzz.backend.ai.service;

import com.krickbuzz.backend.match.dto.MatchFacts;
import com.krickbuzz.backend.match.service.MatchService;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;

/** Read-only match data available to one fan question and one match ID. */
public class MatchQuestionTools {
    private final MatchService matches;
    private final String matchId;
    private final Integer selectedCycle;

    public MatchQuestionTools(MatchService matches, String matchId, Integer selectedCycle) {
        this.matches = matches;
        this.matchId = matchId;
        this.selectedCycle = selectedCycle;
    }

    /** Lists stored cycles so the model can resolve phrases such as last match. */
    @Tool(description = "List this match's stored cycles, newest first, with format, status and result. Use this to identify a historical cycle mentioned by the fan.")
    public List<Map<String, Object>> listCycles() {
        if (selectedCycle != null) return List.of(Map.of("cycle", selectedCycle));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cycles = (List<Map<String, Object>>) matches.cycles(matchId).get("cycles");
        return cycles.stream().limit(20).toList();
    }

    /** Reads fresh statistics for the live or explicitly selected cycle. */
    @Tool(description = "Get the current match's authoritative teams, format, result and innings scores. If the fan supplied an explicit cycle, this returns that cycle instead.")
    public Map<String, Object> getSelectedMatch() {
        return overview(matches.facts(matchId, selectedCycle));
    }

    /** Finds and reads the latest completed cycle without phrase matching. */
    @Tool(description = "Get the most recent completed match cycle and its authoritative result, innings and player statistics. Use for questions about the previous or last finished match.")
    public Object getLatestCompletedMatch() {
        if (selectedCycle != null) return overview(matches.facts(matchId, selectedCycle));
        Integer cycle = matches.latestCompletedCycle(matchId);
        return cycle == null ? Map.of("message", "No completed match cycle is stored yet.")
                : overview(matches.facts(matchId, cycle));
    }

    /** Reads one historical cycle chosen from the stored cycle list. */
    @Tool(description = "Get authoritative details for a stored match cycle by its cycle number. Use after listCycles when the fan asks about a specific older match.")
    public Object getCycle(int cycle) {
        if (selectedCycle != null && cycle != selectedCycle)
            return Map.of("message", "The request is limited to the explicitly selected cycle " + selectedCycle + ".");
        if (cycle < 1) return Map.of("message", "Cycle numbers start at 1.");
        try { return overview(matches.facts(matchId, cycle)); }
        catch (MatchService.MatchNotFound error) { return Map.of("message", "That cycle is not stored for this match."); }
    }

    /** Reads player batting, bowling and fielding totals only when requested. */
    @Tool(description = "Get the authoritative batting, bowling and fielding statistics for players in the current or explicitly selected match cycle.")
    public Map<String, Object> getSelectedPlayerStats() {
        MatchFacts facts = matches.facts(matchId, selectedCycle);
        return Map.of("cycle", facts.cycle(), "players", facts.players());
    }

    /** Reads a historical scorecard when a fan asks about its players. */
    @Tool(description = "Get the authoritative player statistics for a stored historical cycle number.")
    public Object getCyclePlayerStats(int cycle) {
        if (selectedCycle != null && cycle != selectedCycle)
            return Map.of("message", "The request is limited to the explicitly selected cycle " + selectedCycle + ".");
        if (cycle < 1) return Map.of("message", "Cycle numbers start at 1.");
        try {
            MatchFacts facts = matches.facts(matchId, cycle);
            return Map.of("cycle", cycle, "players", facts.players());
        } catch (MatchService.MatchNotFound error) {
            return Map.of("message", "That cycle is not stored for this match.");
        }
    }

    /** Reads only the latest twelve persisted deliveries for live context. */
    @Tool(description = "Get up to twelve recent deliveries for the current or explicitly selected cycle when recent momentum matters.")
    public Map<String, Object> getRecentDeliveries() {
        MatchFacts facts = matches.facts(matchId, selectedCycle);
        return Map.of("cycle", facts.cycle(), "recentDeliveries", facts.recentBalls());
    }

    /** Gives a recorded score or result only when both AI providers are unavailable. */
    public String outageAnswer() {
        MatchFacts facts = matches.facts(matchId, selectedCycle);
        if ("COMPLETE".equals(facts.status()) && facts.result() != null && !facts.result().isBlank())
            return "Match analysis is temporarily unavailable. " + facts.result();
        if (!facts.innings().isEmpty()) {
            Map<String, Object> innings = facts.innings().getLast();
            return "Match analysis is temporarily unavailable. " + innings.get("battingTeam") + " is "
                    + innings.get("runs") + "/" + innings.get("wickets") + " after " + innings.get("overs") + " overs.";
        }
        return "Match analysis is temporarily unavailable. Please try again shortly.";
    }

    /** Presents only match-level facts; other tools provide player and ball details. */
    private Map<String, Object> overview(MatchFacts facts) {
        return Map.of("matchId", facts.matchId(), "cycle", facts.cycle(), "format", facts.format(),
                "status", facts.status(), "result", facts.result() == null ? "" : facts.result(),
                "teamA", facts.teamA(), "teamB", facts.teamB(), "innings", facts.innings());
    }
}
