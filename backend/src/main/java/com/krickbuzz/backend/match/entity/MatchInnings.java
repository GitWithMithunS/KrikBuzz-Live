package com.krickbuzz.backend.match.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Score and active-player cursor for one innings. */
@Entity @Table(name = "innings") @IdClass(InningsId.class)
@Getter @Setter @NoArgsConstructor
public class MatchInnings {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Id private int cycle;
    @Id private int number;
    @Column(name = "batting_team", nullable = false, length = 80) private String battingTeam;
    @Column(name = "bowling_team", nullable = false, length = 80) private String bowlingTeam;
    @Column(name = "target_runs") private Integer targetRuns;
    private int runs;
    private int wickets;
    @Column(name = "legal_balls") private int legalBalls;
    @Column(name = "delivery_count") private int deliveryCount;
    @Column(name = "striker_number") private int strikerNumber = 1;
    @Column(name = "non_striker_number") private int nonStrikerNumber = 2;
    @Column(name = "next_batter_number") private int nextBatterNumber = 3;
    @Column(nullable = false, length = 16) private String status;

    public MatchInnings(String matchId, int cycle, int number, String battingTeam, String bowlingTeam, Integer targetRuns) {
        this.matchId = matchId; this.cycle = cycle; this.number = number;
        this.battingTeam = battingTeam; this.bowlingTeam = bowlingTeam;
        this.targetRuns = targetRuns; this.status = "LIVE";
    }
}
