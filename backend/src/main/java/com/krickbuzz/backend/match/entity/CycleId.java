package com.krickbuzz.backend.match.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite key for one numbered match cycle. */
public class CycleId implements Serializable {
    public String matchId;
    public int cycle;

    public CycleId() {}
    public CycleId(String matchId, int cycle) { this.matchId = matchId; this.cycle = cycle; }
    @Override public boolean equals(Object other) {
        return other instanceof CycleId id && cycle == id.cycle && Objects.equals(matchId, id.matchId);
    }
    @Override public int hashCode() { return Objects.hash(matchId, cycle); }
}
