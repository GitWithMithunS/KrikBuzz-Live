package com.krickbuzz.backend.match.service;

import java.util.List;
import java.util.Map;
import com.krickbuzz.backend.match.domain.InningsRules;
import com.krickbuzz.backend.match.domain.PlayerStatsDelta;
import com.krickbuzz.backend.match.domain.Scoring;
import com.krickbuzz.backend.match.dto.MatchFacts;
import com.krickbuzz.backend.match.repository.MatchRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class MatchService {
    public record BallCommitted(String matchId, long seq) {}
    public record OverFinished(String matchId, int cycle, int innings, int over) {}
    public record PredictionWindow(int cycle, String format, String cycleStatus, int currentInnings, int maxOvers) {}
    public record OverOutcome(String status, int runs) {}
    public static class MatchNotFound extends RuntimeException {}
    public static class CycleNotComplete extends RuntimeException {}

    private final MatchRepository repository;
    private final ApplicationEventPublisher events;

    public MatchService(MatchRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    /** Simulates, persists, and publishes one authoritative delivery. */
    @Transactional
    public Map<String, Object> tick() {
        MatchRepository.State state = repository.lockState();
        long previousSeq = state.lastSeq();
        int cycle = state.currentCycle();
        if (cycle == 0 || "COMPLETE".equals(repository.cycleStatus(cycle))) {
            cycle = startCycle(cycle + 1);
        }
        MatchRepository.Cycle meta = repository.cycle(cycle);
        MatchRepository.Innings inning = repository.liveInnings(cycle);
        int inningsNumber = inning.number();
        int legalBalls = inning.legalBalls();
        int deliveryIndex = inning.deliveryCount() + 1;
        int strikerNumber = inning.strikerNumber();
        int nonStrikerNumber = inning.nonStrikerNumber();
        int nextBatterNumber = inning.nextBatterNumber();
        String battingTeam = inning.battingTeam();
        String bowlingTeam = inning.bowlingTeam();
        int bowlerNumber = (legalBalls / 6) % 5 + 1;
        long strikerId = repository.playerId(cycle, battingTeam, strikerNumber);
        long nonStrikerId = repository.playerId(cycle, battingTeam, nonStrikerNumber);
        long bowlerId = repository.playerId(cycle, bowlingTeam, bowlerNumber);
        Scoring.Delivery input = simulated(previousSeq + 1);
        Long fielderId = "CAUGHT".equals(input.wicketKind()) ? repository.playerId(cycle, bowlingTeam, (bowlerNumber % 11) + 1) : null;
        Scoring.Score before = new Scoring.Score(inning.runs(), inning.wickets(), legalBalls);
        Scoring.Score after = before.apply(input);
        long seq = previousSeq + 1;
        repository.insertDelivery(seq, cycle, inningsNumber, deliveryIndex, before, after,
                strikerId, nonStrikerId, bowlerId, fielderId, input);
        repository.setLastSeq(seq);
        repository.updatePlayerStats(cycle, strikerId, bowlerId, fielderId, PlayerStatsDelta.from(input));

        int firstRuns = inningsNumber == 2 ? repository.firstInningsRuns(cycle) : 0;
        boolean ended = InningsRules.ended(meta.format(), inningsNumber, after, firstRuns);
        if (input.wicket() && after.wickets() < 10) strikerNumber = nextBatterNumber++;
        if (input.runningRuns() % 2 != 0) {
            int temporary = strikerNumber; strikerNumber = nonStrikerNumber; nonStrikerNumber = temporary;
        }
        if (input.legal() && after.legalBalls() % 6 == 0) {
            int temporary = strikerNumber; strikerNumber = nonStrikerNumber; nonStrikerNumber = temporary;
        }
        repository.updateInnings(cycle, inningsNumber, after, deliveryIndex,
                strikerNumber, nonStrikerNumber, nextBatterNumber, ended);
        if (ended) finishInnings(cycle, inningsNumber, meta, after);
        boolean overFinished = ended || input.legal() && after.legalBalls() % 6 == 0;
        int completedCycle = cycle;
        int completedOver = before.over();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** Notifies live consumers only after the delivery transaction commits. */
            @Override public void afterCommit() {
                events.publishEvent(new BallCommitted("demo", seq));
                if (overFinished) events.publishEvent(new OverFinished("demo", completedCycle, inningsNumber, completedOver));
            }
        });
        return repository.ball(seq);
    }

    /** Starts the next alternating T20 or ODI cycle and its player roster. */
    private int startCycle(int cycle) {
        String format = InningsRules.format(cycle);
        repository.createCycle(cycle, format, "Krickbuzz A", "Krickbuzz B");
        for (String team : List.of("Krickbuzz A", "Krickbuzz B")) {
            for (int position = 1; position <= 11; position++) {
                repository.createPlayer(cycle, team, team + " Player " + position, position);
            }
        }
        repository.createFirstInnings(cycle, "Krickbuzz A", "Krickbuzz B");
        return cycle;
    }

    /** Opens a chase after innings one, or stores the final result after innings two. */
    private void finishInnings(int cycle, int number, MatchRepository.Cycle meta, Scoring.Score score) {
        if (number == 1) {
            repository.createSecondInnings(cycle, "Krickbuzz B", "Krickbuzz A", score.runs() + 1);
            return;
        }
        int firstRuns = repository.firstInningsRuns(cycle);
        String result = InningsRules.result(firstRuns, score.runs(), meta.teamA(), meta.teamB());
        repository.completeCycle(cycle, result);
    }

    /** Produces repeatable demo deliveries from the global sequence. */
    static Scoring.Delivery simulated(long seq) {
        int index = (int) (seq % 37);
        if (index == 36) return new Scoring.Delivery(0, 0, 0, 0, 0, 0, seq % 2 == 0 ? "BOWLED" : "CAUGHT");
        if (index == 13) return new Scoring.Delivery(0, 1, 0, 0, 0, 0, null);
        if (index == 23) return new Scoring.Delivery(1, 0, 1, 0, 0, 0, null);
        if (index == 17) return new Scoring.Delivery(0, 0, 0, 2, 0, 0, null);
        if (index == 19) return new Scoring.Delivery(0, 0, 0, 0, 1, 0, null);
        int runs = switch (index % 11) { case 0 -> 6; case 1, 2 -> 4; default -> index % 3; };
        return new Scoring.Delivery(runs, 0, 0, 0, 0, 0, null);
    }
    /** Lists the current demo cycle as a match card. */
    public Map<String, Object> matches() { return Map.of("matches", repository.currentMatches()); }

    /** Returns all committed deliveries after a sequence for REST catch-up. */
    public Map<String, Object> balls(String matchId, long since) {
        if (since < 0) throw new IllegalArgumentException("since must be nonnegative");
        requireMatch(matchId);
        return Map.of("balls", repository.balls(matchId, since), "lastSeq", highWater(matchId));
    }

    /** Returns the committed high-water sequence used by WebSocket replay. */
    public long highWater(String matchId) {
        Long value = repository.highWater(matchId);
        if (value == null) throw new MatchNotFound();
        return value;
    }

    /** Returns the current persisted cycle for a known match. */
    public int currentCycle(String matchId) {
        requireMatch(matchId);
        return repository.currentCycle(matchId);
    }

    /** Returns the most recent finished cycle for a previous-match question. */
    public Integer latestCompletedCycle(String matchId) {
        requireMatch(matchId);
        return repository.latestCompletedCycle(matchId);
    }

    /** Locks the current match cycle for a prediction submitted in the caller's transaction. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public PredictionWindow lockPredictionWindow(String matchId) {
        MatchRepository.PredictionWindow value = repository.lockPredictionWindow(matchId);
        if (value == null) throw new MatchNotFound();
        int maxOvers = value.cycle() == 0 ? 0 : InningsRules.maxLegalBalls(value.format()) / 6;
        return new PredictionWindow(value.cycle(), value.format(), value.cycleStatus(), value.currentInnings(), maxOvers);
    }

    /** Reports whether the target over has already received a delivery. */
    public boolean overStarted(String matchId, int cycle, int innings, int over) {
        return repository.overStarted(matchId, cycle, innings, over);
    }

    /** Derives completed or unplayed over outcomes from authoritative match data. */
    @Transactional(readOnly = true)
    public OverOutcome overOutcome(String matchId, int cycle, int innings, int over) {
        MatchRepository.OverData data = repository.overData(matchId, cycle, innings, over);
        if (data.started() && (data.endingLegalBalls() >= (over + 1) * 6 || data.inningsComplete()))
            return new OverOutcome("COMPLETE", data.runs());
        if (!data.started() && (data.inningsComplete() || data.cycleComplete()))
            return new OverOutcome("VOID", 0);
        return new OverOutcome("PENDING", 0);
    }

    /** Returns a bounded ordered batch for replay and live catch-up. */
    public List<Map<String, Object>> ballRange(String matchId, long since, long through, int limit) {
        if (since < 0 || through < since || limit < 1) throw new IllegalArgumentException("Invalid ball range");
        return repository.ballRange(matchId, since, through, limit);
    }

    /** Lists preserved T20 and ODI cycles for a match. */
    public Map<String, Object> cycles(String matchId) {
        requireMatch(matchId);
        return Map.of("cycles", repository.cycles(matchId));
    }

    /** Assembles the stored result and player totals of a completed cycle. */
    public Map<String, Object> summary(String matchId, int cycle) {
        requireMatch(matchId);
        Map<String, Object> match = repository.summaryCycle(matchId, cycle);
        if (match == null) throw new MatchNotFound();
        if (!"COMPLETE".equals(match.get("status"))) throw new CycleNotComplete();
        return Map.of("matchId", matchId, "cycle", cycle, "format", match.get("format"),
                "result", match.get("result"), "teams", List.of(match.get("teamA"), match.get("teamB")),
                "innings", repository.summaryInnings(matchId, cycle), "players", repository.summaryPlayers(matchId, cycle));
    }

    /** Reads a cycle's authoritative player totals even before it finishes. */
    @Transactional(readOnly = true)
    public Map<String, Object> scorecard(String matchId, int cycle) {
        requireMatch(matchId);
        Map<String, Object> match = repository.summaryCycle(matchId, cycle);
        if (match == null) throw new MatchNotFound();
        return Map.of("matchId", matchId, "cycle", cycle, "format", match.get("format"),
                "status", match.get("status"), "result", match.get("result"),
                "teams", List.of(match.get("teamA"), match.get("teamB")),
                "innings", repository.summaryInnings(matchId, cycle), "players", repository.summaryPlayers(matchId, cycle));
    }

    /** Supplies stored current or historical statistics to Ask the Match. */
    @Transactional(readOnly = true)
    public MatchFacts facts(String matchId, Integer requestedCycle) {
        requireMatch(matchId);
        int cycle = requestedCycle == null ? repository.currentCycle(matchId) : requestedCycle;
        if (cycle < 1) throw new MatchNotFound();
        Map<String, Object> meta = repository.summaryCycle(matchId, cycle);
        if (meta == null) throw new MatchNotFound();
        return new MatchFacts(matchId, cycle, (String) meta.get("format"), (String) meta.get("status"),
                (String) meta.get("result"), (String) meta.get("teamA"), (String) meta.get("teamB"),
                repository.summaryInnings(matchId, cycle), repository.summaryPlayers(matchId, cycle),
                repository.recentBalls(matchId, cycle));
    }

    /** Rejects unknown match identities before reading their history. */
    public void requireMatch(String id) {
        if (!repository.matchExists(id)) throw new MatchNotFound();
    }
}
