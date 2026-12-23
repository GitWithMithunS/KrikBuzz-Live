package com.krickbuzz.backend.match.domain;

/** Per-delivery changes to persisted batting and bowling totals. */
public record PlayerStatsDelta(int battingRuns, int ballsFaced, int fours, int sixes,
                               boolean dismissed, int bowlingLegalBalls, int runsConceded,
                               int wickets, int wides, int noBalls) {
    /** Derives stat credits from an authoritative delivery. */
    public static PlayerStatsDelta from(Scoring.Delivery ball) {
        return new PlayerStatsDelta(ball.batterRuns(), ball.wide() == 0 ? 1 : 0,
                ball.batterRuns() == 4 ? 1 : 0, ball.batterRuns() == 6 ? 1 : 0,
                ball.wicket(), ball.legal() ? 1 : 0, ball.bowlerConceded(),
                ball.bowlerWicket() ? 1 : 0, ball.wide(), ball.noBall());
    }
}
