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

/** Persisted delivery and score snapshot used by REST and WebSocket replay. */
@Entity @Table(name = "deliveries") @IdClass(DeliveryId.class)
@Getter @Setter @NoArgsConstructor
public class MatchDelivery {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Id private long seq;
    private int cycle;
    @Column(name = "innings_number") private int inningsNumber;
    @Column(name = "delivery_index") private int deliveryIndex;
    @Column(name = "over_number") private int overNumber;
    @Column(name = "ball_number") private int ballNumber;
    @Column(name = "striker_id") private long strikerId;
    @Column(name = "non_striker_id") private long nonStrikerId;
    @Column(name = "bowler_id") private long bowlerId;
    @Column(name = "fielder_id") private Long fielderId;
    @Column(name = "batter_runs") private int batterRuns;
    private int wide;
    @Column(name = "no_ball") private int noBall;
    private int bye;
    @Column(name = "leg_bye") private int legBye;
    private int penalty;
    @Column(name = "total_runs") private int totalRuns;
    @Column(name = "legal_delivery") private boolean legalDelivery;
    private boolean wicket;
    @Column(name = "wicket_kind", length = 20) private String wicketKind;
    @Column(name = "score_runs") private int scoreRuns;
    @Column(name = "score_wickets") private int scoreWickets;
    @Column(name = "score_legal_balls") private int scoreLegalBalls;
    @Column(name = "occurred_at", insertable = false, updatable = false) private Timestamp occurredAt;

    public MatchDelivery(String matchId, long seq) {
        this.matchId = matchId; this.seq = seq;
    }
}
