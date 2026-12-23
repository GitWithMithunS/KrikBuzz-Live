package com.krickbuzz.backend.match.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Authoritative batting, bowling, and fielding totals for one player. */
@Entity @Table(name = "player_match_summaries") @IdClass(PlayerSummaryId.class)
@Getter @Setter @NoArgsConstructor
public class PlayerMatchSummary {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Id private int cycle;
    @Id @Column(name = "player_id") private long playerId;
    @Column(name = "batting_runs") private int battingRuns;
    @Column(name = "balls_faced") private int ballsFaced;
    private int fours;
    private int sixes;
    private boolean dismissed;
    @Column(name = "bowling_legal_balls") private int bowlingLegalBalls;
    @Column(name = "runs_conceded") private int runsConceded;
    private int wickets;
    private int wides;
    @Column(name = "no_balls") private int noBalls;
    private int catches;
    @Column(name = "run_outs") private int runOuts;

    public PlayerMatchSummary(String matchId, int cycle, long playerId) {
        this.matchId = matchId; this.cycle = cycle; this.playerId = playerId;
    }
}
