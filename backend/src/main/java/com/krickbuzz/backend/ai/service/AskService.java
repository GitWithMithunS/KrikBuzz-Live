package com.krickbuzz.backend.ai.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.krickbuzz.backend.match.dto.MatchFacts;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.stereotype.Service;

/** Resolves supported match questions from stored facts before model phrasing. */
@Service
public class AskService {
    private static final String NO_DATA = "The available match data cannot answer that question.";
    private static final String OUTSIDE = "I can answer questions about this match and its stored cycles only.";
    private static final Pattern PLAYER = Pattern.compile("\\bplayer\\s+(\\d{1,2})\\b", Pattern.CASE_INSENSITIVE);
    private final MatchService matches;
    private final AiServices ai;

    public AskService(MatchService matches, AiServices ai) { this.matches = matches; this.ai = ai; }

    /** Refuses off-topic requests and asks the model to echo only a database answer. */
    public String answer(String matchId, Integer cycle, String question) {
        String q = question.strip().toLowerCase(Locale.ROOT);
        Integer selectedCycle = cycle;
        if (selectedCycle == null && (q.contains("previous match") || q.contains("last match")
                || q.contains("most recent completed match"))) {
            selectedCycle = matches.latestCompletedCycle(matchId);
            if (selectedCycle == null) return NO_DATA;
        }
        MatchFacts facts = matches.facts(matchId, selectedCycle);
        if (!matchQuestion(q, facts)) return OUTSIDE;
        String answer = derive(facts, q);
        if (answer == null) return NO_DATA;
        String source = "Match " + facts.matchId() + ", cycle " + facts.cycle() + ", format "
                + facts.format() + ". Database answer: " + answer;
        return ai.ask(new AiServices.MatchFacts(matchId, source, answer), question);
    }

    /** Recognizes questions about this match rather than general chat or instructions. */
    private boolean matchQuestion(String q, MatchFacts facts) {
        return q.contains("match") || q.contains("score") || q.contains("run") || q.contains("wicket")
                || q.contains("over") || q.contains("ball") || q.contains("innings") || q.contains("player")
                || q.contains("team") || q.contains("result") || q.contains("won") || q.contains("winner")
                || q.contains("format") || q.contains(facts.teamA().toLowerCase(Locale.ROOT))
                || q.contains(facts.teamB().toLowerCase(Locale.ROOT));
    }

    /** Selects a supported result, score or player fact without model calculations. */
    private String derive(MatchFacts facts, String q) {
        if (q.contains("result") || q.contains("winner") || q.contains("who won"))
            return "COMPLETE".equals(facts.status()) ? "Cycle " + facts.cycle() + ": " + facts.result()
                    : "Cycle " + facts.cycle() + " is still live; there is no result yet.";
        if (q.contains("format")) return "Cycle " + facts.cycle() + " uses the " + facts.format() + " format.";
        if (q.contains("team") && !q.contains("score") && !q.contains("run") && !q.contains("wicket"))
            return "Cycle " + facts.cycle() + " is " + facts.teamA() + " versus " + facts.teamB() + ".";
        Matcher player = PLAYER.matcher(q);
        if (player.find()) return playerAnswer(facts, q, player.group(1));
        if (q.contains("top scorer") || q.contains("most runs")) return topScorer(facts);
        if (q.contains("score") || q.contains("run") || q.contains("wicket") || q.contains("over")
                || q.contains("ball") || q.contains("innings")) return inningsAnswer(facts, q);
        return null;
    }

    /** Finds an unambiguous stored player and reports requested totals. */
    private String playerAnswer(MatchFacts facts, String q, String number) {
        String team = selectedTeam(facts, q);
        if (team == null) return "Please name the team with Player " + number + ".";
        String name = team + " Player " + number;
        Map<String, Object> player = facts.players().stream()
                .filter(item -> name.equalsIgnoreCase((String) item.get("name"))).findFirst().orElse(null);
        if (player == null) return null;
        if (q.contains("wicket")) return name + " took " + player.get("wickets") + " wickets in cycle " + facts.cycle() + ".";
        if (q.contains("catch")) return name + " took " + player.get("catches") + " catches in cycle " + facts.cycle() + ".";
        return name + " scored " + player.get("runs") + " runs from " + player.get("ballsFaced")
                + " balls in cycle " + facts.cycle() + ".";
    }

    /** Names the leading run scorer using persisted player totals. */
    private String topScorer(MatchFacts facts) {
        Map<String, Object> leader = facts.players().stream()
                .max(Comparator.comparingInt(item -> ((Number) item.get("runs")).intValue())).orElse(null);
        if (leader == null) return null;
        return leader.get("name") + " has " + leader.get("runs") + " runs in cycle " + facts.cycle() + ".";
    }

    /** Reports the selected team's innings or the latest innings score. */
    private String inningsAnswer(MatchFacts facts, String q) {
        List<Map<String, Object>> innings = facts.innings();
        if (innings.isEmpty()) return null;
        String team = selectedTeam(facts, q);
        Map<String, Object> target = team == null ? innings.getLast() : innings.stream()
                .filter(item -> team.equals(item.get("battingTeam"))).findFirst().orElse(null);
        if (target == null) return null;
        return target.get("battingTeam") + " scored " + target.get("runs") + "/" + target.get("wickets")
                + " in " + target.get("overs") + " overs in cycle " + facts.cycle() + ".";
    }

    /** Identifies a team named in the question, if exactly one is present. */
    private String selectedTeam(MatchFacts facts, String q) {
        boolean a = q.contains(facts.teamA().toLowerCase(Locale.ROOT));
        boolean b = q.contains(facts.teamB().toLowerCase(Locale.ROOT));
        return a == b ? null : a ? facts.teamA() : facts.teamB();
    }
}
