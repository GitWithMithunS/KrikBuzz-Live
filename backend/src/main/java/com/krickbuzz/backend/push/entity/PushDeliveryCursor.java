package com.krickbuzz.backend.push.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Last committed ball inspected for wicket push delivery. */
@Entity
@Table(name = "push_delivery_cursors")
public class PushDeliveryCursor {
    @Id
    @Column(name = "match_id", length = 32)
    private String matchId;
    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    protected PushDeliveryCursor() {}
    public PushDeliveryCursor(String matchId, long lastSeq) { this.matchId = matchId; this.lastSeq = lastSeq; }
    public String getMatchId() { return matchId; }
    public long getLastSeq() { return lastSeq; }
    public void setLastSeq(long lastSeq) { this.lastSeq = lastSeq; }
}
