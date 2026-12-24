package com.krickbuzz.backend.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

/** Durable delivery discovery and commentary completion cursors. */
@Entity @Table(name = "ai_match_state")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiMatchState {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Column(name = "last_discovered_seq", nullable = false) private long lastDiscoveredSeq;
    @Column(name = "last_event_seq", nullable = false) private long lastEventSeq;

    /** Records the last ball for which a durable commentary job exists. */
    public void discovered(long seq) { lastDiscoveredSeq = seq; }
    /** Assigns an ordered event cursor when commentary finishes. */
    public long nextEventSequence() { return ++lastEventSeq; }
}
