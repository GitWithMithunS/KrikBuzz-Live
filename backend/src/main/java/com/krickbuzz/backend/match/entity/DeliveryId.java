package com.krickbuzz.backend.match.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite key preserving a match-wide delivery sequence. */
public class DeliveryId implements Serializable {
    public String matchId;
    public long seq;

    public DeliveryId() {}
    public DeliveryId(String matchId, long seq) { this.matchId = matchId; this.seq = seq; }
    @Override public boolean equals(Object other) {
        return other instanceof DeliveryId id && seq == id.seq && Objects.equals(matchId, id.matchId);
    }
    @Override public int hashCode() { return Objects.hash(matchId, seq); }
}
