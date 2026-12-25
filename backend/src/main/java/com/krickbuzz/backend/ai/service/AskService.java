package com.krickbuzz.backend.ai.service;

import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.stereotype.Service;

/** Gives the match assistant read-only tools scoped to one fan request. */
@Service
public class AskService {
    private final MatchService matches;
    private final AiServices ai;

    public AskService(MatchService matches, AiServices ai) { this.matches = matches; this.ai = ai; }

    /** Lets the model retrieve the match details it needs and write the answer. */
    public String answer(String matchId, Integer cycle, String question) {
        matches.requireMatch(matchId);
        if (cycle != null) matches.facts(matchId, cycle);
        return ai.ask(new MatchQuestionTools(matches, matchId, cycle), question);
    }
}
