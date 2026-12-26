package com.krickbuzz.backend.match.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.krickbuzz.backend.match.domain.Scoring;
import com.krickbuzz.backend.match.domain.PlayerStatsDelta;
import com.krickbuzz.backend.match.dto.MatchViews;
import com.krickbuzz.backend.match.entity.CycleId;
import com.krickbuzz.backend.match.entity.DeliveryId;
import com.krickbuzz.backend.match.entity.InningsId;
import com.krickbuzz.backend.match.entity.MatchCycle;
import com.krickbuzz.backend.match.entity.MatchDelivery;
import com.krickbuzz.backend.match.entity.MatchInnings;
import com.krickbuzz.backend.match.entity.MatchPlayer;
import com.krickbuzz.backend.match.entity.MatchState;
import com.krickbuzz.backend.match.entity.PlayerMatchSummary;
import com.krickbuzz.backend.match.entity.PlayerSummaryId;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/** Coordinates the match module's Spring Data repositories without owning match rules. */
@Repository
public class MatchRepository {
    public record State(long lastSeq, int currentCycle) {}
    public record Cycle(String format, String teamA, String teamB) {}
    public record Innings(int number, int runs, int wickets, int legalBalls, int deliveryCount,
                          int strikerNumber, int nonStrikerNumber, int nextBatterNumber,
                          String battingTeam, String bowlingTeam) {}
    public record PredictionWindow(int cycle, String format, String cycleStatus, int currentInnings) {}
    public record OverData(boolean started, boolean inningsComplete, boolean cycleComplete,
                           int runs, int endingLegalBalls) {}

    private static final String DEMO = "demo";
    private final MatchStateRepository states;
    private final MatchCycleRepository cycles;
    private final MatchInningsRepository innings;
    private final MatchPlayerRepository players;
    private final PlayerSummaryRepository summaries;
    private final MatchDeliveryRepository deliveries;
    private final EntityManager entityManager;

    public MatchRepository(MatchStateRepository states, MatchCycleRepository cycles,
                           MatchInningsRepository innings, MatchPlayerRepository players,
                           PlayerSummaryRepository summaries, MatchDeliveryRepository deliveries,
                           EntityManager entityManager) {
        this.states = states; this.cycles = cycles; this.innings = innings;
        this.players = players; this.summaries = summaries; this.deliveries = deliveries;
        this.entityManager = entityManager;
    }

    /** Ensures the demo identity exists, then locks its sequence cursor. */
    public State lockState() {
        states.ensureDemo();
        MatchState state = states.lockById(DEMO).orElseThrow();
        return new State(state.getLastSeq(), state.getCurrentCycle());
    }

    /** Reads the current cycle's persisted status. */
    public String cycleStatus(int cycle) { return cycleEntity(cycle).getStatus(); }

    /** Reads cycle teams and format for scoring decisions. */
    public Cycle cycle(int cycle) {
        MatchCycle match = cycleEntity(cycle);
        return new Cycle(match.getFormat(), match.getTeamA(), match.getTeamB());
    }

    /** Reads the live innings score and batter cursor. */
    public Innings liveInnings(int cycle) {
        MatchInnings value = innings.findByMatchIdAndCycleAndStatus(DEMO, cycle, "LIVE").orElseThrow();
        return new Innings(value.getNumber(), value.getRuns(), value.getWickets(), value.getLegalBalls(),
                value.getDeliveryCount(), value.getStrikerNumber(), value.getNonStrikerNumber(),
                value.getNextBatterNumber(), value.getBattingTeam(), value.getBowlingTeam());
    }

    /** Resolves a player's stable database ID for this cycle. */
    public long playerId(int cycle, String team, int position) {
        return players.findByMatchIdAndCycleAndTeamAndBattingPosition(DEMO, cycle, team, position)
                .orElseThrow().getId();
    }

    /** Persists one delivery with its score snapshot. */
    public void insertDelivery(long seq, int cycle, int inningsNumber, int deliveryIndex,
                               Scoring.Score before, Scoring.Score after, long strikerId, long nonStrikerId,
                               long bowlerId, Long fielderId, Scoring.Delivery input) {
        MatchDelivery ball = new MatchDelivery(DEMO, seq);
        ball.setCycle(cycle); ball.setInningsNumber(inningsNumber); ball.setDeliveryIndex(deliveryIndex);
        ball.setOverNumber(before.over()); ball.setBallNumber(before.nextBall());
        ball.setStrikerId(strikerId); ball.setNonStrikerId(nonStrikerId);
        ball.setBowlerId(bowlerId); ball.setFielderId(fielderId);
        ball.setBatterRuns(input.batterRuns()); ball.setWide(input.wide()); ball.setNoBall(input.noBall());
        ball.setBye(input.bye()); ball.setLegBye(input.legBye()); ball.setPenalty(input.penalty());
        ball.setTotalRuns(input.total()); ball.setLegalDelivery(input.legal());
        ball.setWicket(input.wicket()); ball.setWicketKind(input.wicketKind());
        ball.setScoreRuns(after.runs()); ball.setScoreWickets(after.wickets()); ball.setScoreLegalBalls(after.legalBalls());
        ball = deliveries.saveAndFlush(ball);
        entityManager.refresh(ball);
    }

    /** Advances the locked match-wide sequence cursor. */
    public void setLastSeq(long seq) { states.findById(DEMO).orElseThrow().setLastSeq(seq); }

    /** Adds delivery statistics to the participating players. */
    public void updatePlayerStats(int cycle, long strikerId, long bowlerId, Long fielderId, PlayerStatsDelta delta) {
        PlayerMatchSummary batter = summary(cycle, strikerId);
        batter.setBattingRuns(batter.getBattingRuns() + delta.battingRuns());
        batter.setBallsFaced(batter.getBallsFaced() + delta.ballsFaced());
        batter.setFours(batter.getFours() + delta.fours());
        batter.setSixes(batter.getSixes() + delta.sixes());
        batter.setDismissed(batter.isDismissed() || delta.dismissed());
        PlayerMatchSummary bowler = summary(cycle, bowlerId);
        bowler.setBowlingLegalBalls(bowler.getBowlingLegalBalls() + delta.bowlingLegalBalls());
        bowler.setRunsConceded(bowler.getRunsConceded() + delta.runsConceded());
        bowler.setWickets(bowler.getWickets() + delta.wickets());
        bowler.setWides(bowler.getWides() + delta.wides());
        bowler.setNoBalls(bowler.getNoBalls() + delta.noBalls());
        if (fielderId != null) {
            PlayerMatchSummary fielder = summary(cycle, fielderId);
            fielder.setCatches(fielder.getCatches() + 1);
        }
    }

    /** Reads the first-innings score used to evaluate a chase. */
    public int firstInningsRuns(int cycle) {
        return innings.findById(new InningsId(DEMO, cycle, 1)).orElseThrow().getRuns();
    }

    /** Updates the score, striker positions, and innings status. */
    public void updateInnings(int cycle, int number, Scoring.Score score, int deliveryIndex,
                              int strikerNumber, int nonStrikerNumber, int nextBatterNumber, boolean ended) {
        MatchInnings value = innings.findById(new InningsId(DEMO, cycle, number)).orElseThrow();
        value.setRuns(score.runs()); value.setWickets(score.wickets()); value.setLegalBalls(score.legalBalls());
        value.setDeliveryCount(deliveryIndex); value.setStrikerNumber(strikerNumber);
        value.setNonStrikerNumber(nonStrikerNumber); value.setNextBatterNumber(nextBatterNumber);
        value.setStatus(ended ? "COMPLETE" : "LIVE");
    }

    /** Starts a cycle and moves the demo cursor to it. */
    public void createCycle(int cycle, String format, String teamA, String teamB) {
        cycles.saveAndFlush(new MatchCycle(DEMO, cycle, format, teamA, teamB));
        states.findById(DEMO).orElseThrow().setCurrentCycle(cycle);
    }

    /** Creates a roster player and their zeroed summary row. */
    public void createPlayer(int cycle, String team, String displayName, int position) {
        MatchPlayer player = players.saveAndFlush(new MatchPlayer(DEMO, cycle, team, displayName, position));
        summaries.save(new PlayerMatchSummary(DEMO, cycle, player.getId()));
    }

    /** Opens the first innings for a new cycle. */
    public void createFirstInnings(int cycle, String battingTeam, String bowlingTeam) {
        innings.saveAndFlush(new MatchInnings(DEMO, cycle, 1, battingTeam, bowlingTeam, null));
    }

    /** Opens the chase with its authoritative target. */
    public void createSecondInnings(int cycle, String battingTeam, String bowlingTeam, int targetRuns) {
        innings.saveAndFlush(new MatchInnings(DEMO, cycle, 2, battingTeam, bowlingTeam, targetRuns));
    }

    /** Stores the final result and completion timestamp. */
    public void completeCycle(int cycle, String result) {
        MatchCycle value = cycleEntity(cycle);
        value.setStatus("COMPLETE"); value.setResultText(result); value.setCompletedAt(Timestamp.from(Instant.now()));
    }

    /** Reads the current card for each match identity. */
    public List<Map<String, Object>> currentMatches() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (MatchState state : states.findAll()) {
            if (state.getCurrentCycle() == 0) continue;
            MatchCycle cycle = cycles.findById(new CycleId(state.getId(), state.getCurrentCycle())).orElseThrow();
            MatchInnings current = innings.findFirstByMatchIdAndCycleOrderByNumberDesc(state.getId(), cycle.getCycle()).orElseThrow();
            result.add(MatchViews.current(cycle, current));
        }
        return result;
    }

    /** Checks whether a match identity exists. */
    public boolean matchExists(String id) { return states.existsById(id); }

    /** Reads the active cycle without exposing match storage to another module. */
    public int currentCycle(String id) { return states.findById(id).orElseThrow().getCurrentCycle(); }

    /** Reads the most recently completed cycle without loading the full history. */
    public Integer latestCompletedCycle(String id) {
        return cycles.findFirstByMatchIdAndStatusOrderByCycleDesc(id, "COMPLETE")
                .map(MatchCycle::getCycle).orElse(null);
    }

    /** Returns every committed delivery after the caller's sequence. */
    public List<Map<String, Object>> balls(String matchId, long since) {
        return deliveries.findAllByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since)
                .stream().map(MatchViews::ball).toList();
    }

    /** Reads the committed match-wide sequence high-water mark. */
    public Long highWater(String matchId) {
        return states.findById(matchId).map(MatchState::getLastSeq).orElse(null);
    }

    /** Locks match state and reads the current cycle for prediction submission. */
    public PredictionWindow lockPredictionWindow(String matchId) {
        MatchState state = states.lockById(matchId).orElse(null);
        if (state == null) return null;
        if (state.getCurrentCycle() == 0) return new PredictionWindow(0, "", "PENDING", 0);
        MatchCycle cycle = cycles.findById(new CycleId(matchId, state.getCurrentCycle())).orElseThrow();
        MatchInnings latest = innings.findFirstByMatchIdAndCycleOrderByNumberDesc(matchId, cycle.getCycle()).orElseThrow();
        return new PredictionWindow(cycle.getCycle(), cycle.getFormat(), cycle.getStatus(), latest.getNumber());
    }

    /** Checks the committed delivery history for an over's opening ball. */
    public boolean overStarted(String matchId, int cycle, int inningsNumber, int overNumber) {
        return deliveries.existsByMatchIdAndCycleAndInningsNumberAndOverNumber(
                matchId, cycle, inningsNumber, overNumber);
    }

    /** Reads stored deliveries and innings state for over settlement. */
    public OverData overData(String matchId, int cycle, int inningsNumber, int overNumber) {
        MatchCycle matchCycle = cycles.findById(new CycleId(matchId, cycle)).orElse(null);
        if (matchCycle == null) return new OverData(false, false, false, 0, 0);
        MatchInnings inning = innings.findById(new InningsId(matchId, cycle, inningsNumber)).orElse(null);
        List<MatchDelivery> balls = deliveries.findAllByMatchIdAndCycleAndInningsNumberAndOverNumberOrderBySeqAsc(
                matchId, cycle, inningsNumber, overNumber);
        int runs = balls.stream().mapToInt(MatchDelivery::getTotalRuns).sum();
        int lastLegal = balls.isEmpty() ? 0 : balls.getLast().getScoreLegalBalls();
        return new OverData(!balls.isEmpty(), inning != null && "COMPLETE".equals(inning.getStatus()),
                "COMPLETE".equals(matchCycle.getStatus()), runs, lastLegal);
    }

    /** Returns a bounded ascending delivery batch for WebSocket replay. */
    public List<Map<String, Object>> ballRange(String matchId, long since, long through, int limit) {
        return deliveries.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
                matchId, since, through, PageRequest.of(0, limit)).stream().map(MatchViews::ball).toList();
    }

    /** Reads the newly stored delivery by its unique sequence. */
    public Map<String, Object> ball(long seq) {
        return MatchViews.ball(deliveries.findById(new DeliveryId(DEMO, seq)).orElseThrow());
    }

    /** Reads newest cycle summaries first. */
    public List<Map<String, Object>> cycles(String matchId) {
        return cycles.findAllByMatchIdOrderByCycleDesc(matchId).stream().map(MatchViews::cycle).toList();
    }

    /** Reads completed-cycle metadata, or null when absent. */
    public Map<String, Object> summaryCycle(String matchId, int cycle) {
        return cycles.findById(new CycleId(matchId, cycle)).map(value -> Map.<String, Object>of(
                "format", value.getFormat(), "status", value.getStatus(),
                "result", value.getResultText() == null ? "" : value.getResultText(),
                "teamA", value.getTeamA(), "teamB", value.getTeamB())).orElse(null);
    }

    /** Reads the ordered player totals for one historical cycle. */
    public List<Map<String, Object>> summaryPlayers(String matchId, int cycle) {
        Map<Long, PlayerMatchSummary> totals = summaries.findAllByMatchIdAndCycle(matchId, cycle).stream()
                .collect(java.util.stream.Collectors.toMap(PlayerMatchSummary::getPlayerId, value -> value));
        List<MatchPlayer> roster = players.findAllByMatchIdAndCycleOrderByTeamAscBattingPositionAsc(matchId, cycle);
        Map<Long, String> names = roster.stream().collect(java.util.stream.Collectors.toMap(
                MatchPlayer::getId, MatchPlayer::getDisplayName));
        Map<Long, Map<String, Object>> dismissals = new java.util.HashMap<>();
        deliveries.findByMatchIdAndCycleAndWicketTrueOrderBySeqAsc(matchId, cycle).forEach(ball ->
                dismissals.putIfAbsent(ball.getStrikerId(), MatchViews.dismissal(ball, names)));
        return roster.stream().map(player -> MatchViews.player(player, totals.get(player.getId()),
                dismissals.get(player.getId()))).toList();
    }

    /** Reads both innings of a completed cycle. */
    public List<Map<String, Object>> summaryInnings(String matchId, int cycle) {
        return innings.findAllByMatchIdAndCycleOrderByNumber(matchId, cycle).stream().map(MatchViews::innings).toList();
    }

    /** Supplies a small chronological delivery window for match analysis. */
    public List<Map<String, Object>> recentBalls(String matchId, int cycle) {
        List<Map<String, Object>> newest = deliveries.findByMatchIdAndCycleOrderBySeqDesc(
                matchId, cycle, PageRequest.of(0, 12)).stream().map(MatchViews::ball).toList();
        List<Map<String, Object>> chronological = new ArrayList<>(newest);
        java.util.Collections.reverse(chronological);
        return chronological;
    }

    /** Loads a cycle for updates and lifecycle reads. */
    private MatchCycle cycleEntity(int cycle) { return cycles.findById(new CycleId(DEMO, cycle)).orElseThrow(); }

    /** Loads one player's stored totals. */
    private PlayerMatchSummary summary(int cycle, long playerId) {
        return summaries.findById(new PlayerSummaryId(DEMO, cycle, playerId)).orElseThrow();
    }
}
