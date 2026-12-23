package com.krickbuzz.backend.prediction.entity;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One fan's prediction for one over in a preserved match cycle. */
@Entity
@Table(name = "predictions")
@Getter @Setter @NoArgsConstructor
public class Prediction {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "match_id", nullable = false, length = 40) private String matchId;
    @Column(nullable = false) private int cycle;
    @Column(name = "innings_number", nullable = false) private int inningsNumber;
    @Column(name = "over_number", nullable = false) private int overNumber;
    @Column(nullable = false, length = 8) private String bucket;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "actual_bucket", length = 8) private String actualBucket;
    private Integer points;
    @Column(name = "submitted_at", nullable = false) private Timestamp submittedAt;
    @Column(name = "scored_at") private Timestamp scoredAt;

    /** Creates an unscored prediction tied to the current match cycle. */
    public Prediction(UUID userId, String matchId, int cycle, int inningsNumber, int overNumber, String bucket) {
        this.id = UUID.randomUUID(); this.userId = userId; this.matchId = matchId;
        this.cycle = cycle; this.inningsNumber = inningsNumber; this.overNumber = overNumber;
        this.bucket = bucket; this.status = "OPEN"; this.submittedAt = Timestamp.from(Instant.now());
    }

    /** Stores a completed over's bucket and awarded points exactly once. */
    public void score(String actualBucket, int points) {
        if (!"OPEN".equals(status)) return;
        this.actualBucket = actualBucket; this.points = points;
        this.status = "SCORED"; this.scoredAt = Timestamp.from(Instant.now());
    }

    /** Closes a prediction whose target over never began. */
    public void voidUnplayed() {
        if ("OPEN".equals(status)) this.status = "VOID";
    }
}
