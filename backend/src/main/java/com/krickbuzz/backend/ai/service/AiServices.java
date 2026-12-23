package com.krickbuzz.backend.ai.service;

import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.springframework.stereotype.Service;

@Service
public class AiServices {
    public record BallFacts(String matchId, long sequence, String description) {}
    public record MatchFacts(String matchId, String authoritativeStatistics, String deterministicAnswer) {}
    public enum Moderation { ALLOW, REJECT }

    private final AiRouter router;
    private final Executor commentaryExecutor;

    public AiServices(AiRouter router, Executor commentaryExecutor) {
        this.router = router;
        this.commentaryExecutor = commentaryExecutor;
    }

    /** Generates commentary off the simulation thread with a deterministic fallback. */
    public CompletableFuture<String> commentary(BallFacts ball) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return router.complete("Write one factual line of cricket commentary using only this delivery: " + ball.description());
            } catch (AiUnavailableException error) {
                return "Delivery " + ball.sequence() + ": " + ball.description();
            }
        }, commentaryExecutor);
    }

    /** Answers from supplied authoritative match facts. */
    public String ask(MatchFacts facts, String question) {
        if (facts.authoritativeStatistics() == null || facts.authoritativeStatistics().isBlank()
                || facts.deterministicAnswer() == null || facts.deterministicAnswer().isBlank()) {
            return "The available match data cannot answer that question.";
        }
        try {
            String phrasing = router.complete("Rephrase this database-derived answer without adding any facts: "
                    + facts.deterministicAnswer() + " Statistics: " + facts.authoritativeStatistics()
                    + " Question: " + question);
            return phrasing.equals(facts.deterministicAnswer()) ? phrasing : facts.deterministicAnswer();
        } catch (AiUnavailableException error) {
            return facts.deterministicAnswer();
        }
    }

    /** Rejects unsafe or uncertain chat content before publication. */
    public Moderation moderate(String text) {
        try {
            String result = router.complete("Classify the following chat message for abuse. Reply with exactly ALLOW or REJECT. Message: " + text);
            if (result.trim().equalsIgnoreCase("ALLOW")) return Moderation.ALLOW;
            if (result.trim().equalsIgnoreCase("REJECT")) return Moderation.REJECT;
            throw new AiUnavailableException("Uncertain moderation result");
        } catch (AiUnavailableException error) {
            String normalized = text.toLowerCase(Locale.ROOT);
            if (normalized.matches(".*\\b(kill yourself|suicide|rape)\\b.*")) return Moderation.REJECT;
            throw new AiUnavailableException("Moderation temporarily unavailable");
        }
    }
}
