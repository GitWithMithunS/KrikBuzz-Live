package com.krickbuzz.backend.match.entity;

import java.sql.Timestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Format, teams, status, and result for one preserved demo cycle. */
@Entity @Table(name = "match_cycles") @IdClass(CycleId.class)
@Getter @Setter @NoArgsConstructor
public class MatchCycle {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Id private int cycle;
    @Column(nullable = false, length = 8) private String format;
    @Column(name = "team_a", nullable = false, length = 80) private String teamA;
    @Column(name = "team_b", nullable = false, length = 80) private String teamB;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "result_text", length = 200) private String resultText;
    @Column(name = "started_at", insertable = false, updatable = false) private Timestamp startedAt;
    @Column(name = "completed_at") private Timestamp completedAt;

    public MatchCycle(String matchId, int cycle, String format, String teamA, String teamB) {
        this.matchId = matchId; this.cycle = cycle; this.format = format;
        this.teamA = teamA; this.teamB = teamB; this.status = "LIVE";
    }
}
