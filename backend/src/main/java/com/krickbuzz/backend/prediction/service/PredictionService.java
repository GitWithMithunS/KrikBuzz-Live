package com.krickbuzz.backend.prediction.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.prediction.domain.PredictionScoring;
import com.krickbuzz.backend.prediction.dto.PredictionRequest;
import com.krickbuzz.backend.prediction.dto.PredictionResponse;
import com.krickbuzz.backend.prediction.dto.PredictionView;
import com.krickbuzz.backend.prediction.entity.Prediction;
import com.krickbuzz.backend.prediction.repository.PredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enforces prediction windows and settles points from stored match results. */
@Service
public class PredictionService {
    public static class DuplicatePrediction extends RuntimeException {}
    public static class PredictionLocked extends RuntimeException {}
    public record ScoreRow(UUID userId, long points, Instant reachedAt) {}

    private final PredictionRepository predictions;
    private final MatchService matches;

    public PredictionService(PredictionRepository predictions, MatchService matches) {
        this.predictions = predictions; this.matches = matches;
    }

    /** Locks match state and accepts exactly one still-future over target. */
    @Transactional
    public PredictionResponse submit(String matchId, UUID userId, PredictionRequest input) {
        if (input.innings() == null || input.over() == null || input.innings() < 1 || input.innings() > 2
                || input.over() < 0 || !PredictionScoring.allowed(input.bucket()))
            throw new IllegalArgumentException("Invalid prediction target or bucket");
        MatchService.PredictionWindow window = matches.lockPredictionWindow(matchId);
        if (window.cycle() > 0 && input.over() >= window.maxOvers())
            throw new IllegalArgumentException("Over is outside the match format");
        if (window.cycle() == 0 || !"LIVE".equals(window.cycleStatus())
                || input.innings() < window.currentInnings()
                || matches.overStarted(matchId, window.cycle(), input.innings(), input.over()))
            throw new PredictionLocked();
        if (predictions.existsByUserIdAndMatchIdAndCycleAndInningsNumberAndOverNumber(
                userId, matchId, window.cycle(), input.innings(), input.over()))
            throw new DuplicatePrediction();
        Prediction saved = predictions.saveAndFlush(new Prediction(userId, matchId, window.cycle(),
                input.innings(), input.over(), input.bucket()));
        return new PredictionResponse(PredictionView.from(saved));
    }

    /** Settles completed overs and voids targets that never began. */
    @Transactional
    public void reconcileOpen() {
        for (Prediction prediction : predictions.lockOpen()) {
            MatchService.OverOutcome outcome = matches.overOutcome(prediction.getMatchId(), prediction.getCycle(),
                    prediction.getInningsNumber(), prediction.getOverNumber());
            if ("COMPLETE".equals(outcome.status())) {
                String actual = PredictionScoring.bucketFor(outcome.runs());
                prediction.score(actual, PredictionScoring.points(prediction.getBucket(), actual));
            } else if ("VOID".equals(outcome.status())) {
                prediction.voidUnplayed();
            }
        }
    }

    /** Aggregates awarded points and when each user reached their total. */
    @Transactional(readOnly = true)
    public List<ScoreRow> scoreRows(String matchId) {
        Map<UUID, List<Prediction>> byUser = predictions.findAllByMatchId(matchId).stream()
                .collect(Collectors.groupingBy(Prediction::getUserId));
        List<ScoreRow> rows = new ArrayList<>();
        for (var group : byUser.entrySet()) {
            long points = group.getValue().stream().filter(p -> "SCORED".equals(p.getStatus()))
                    .mapToLong(p -> p.getPoints()).sum();
            Instant reached = points > 0
                    ? group.getValue().stream().filter(p -> "SCORED".equals(p.getStatus()) && p.getPoints() > 0)
                            .map(p -> p.getScoredAt().toInstant()).max(Instant::compareTo).orElseThrow()
                    : group.getValue().stream().map(p -> p.getSubmittedAt().toInstant())
                            .min(Instant::compareTo).orElseThrow();
            rows.add(new ScoreRow(group.getKey(), points, reached));
        }
        return rows;
    }
}
