
package com.krickbuzz.backend.ai.entity;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

/** One durable commentary job and its eventual published result. */
@Entity @Table(name = "ball_commentary") @IdClass(CommentaryId.class)
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BallCommentary {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Id private long seq;
    @Column(nullable = false, length = 16) private String status;
    @Column(length = 16) private String source;
    @Column(length = 500) private String text;
    @Column(name = "event_seq") private Long eventSeq;
    @Column(name = "claimed_at") private Instant claimedAt;
    @Column(name = "completed_at") private Instant completedAt;

    /** Creates one pending job for a committed delivery. */
    public BallCommentary(String matchId, long seq) {
        this.matchId = matchId; this.seq = seq; this.status = "PENDING";
    }
    /** Stores a completed line with its independent delivery cursor. */
    public void complete(long eventSeq, String text, String source, Instant when) {
        this.eventSeq = eventSeq; this.text = text; this.source = source;
        this.completedAt = when; this.status = "COMPLETE";
    }
}
