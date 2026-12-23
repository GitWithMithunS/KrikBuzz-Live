package com.krickbuzz.backend.match.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite key for an innings within a match cycle. */
public class InningsId implements Serializable {
    public String matchId;
    public int cycle;
    public int number;

    public InningsId() {}
    public InningsId(String matchId, int cycle, int number) {
        this.matchId = matchId; this.cycle = cycle; this.number = number;
    }
    @Override public boolean equals(Object other) {
        return other instanceof InningsId id && cycle == id.cycle && number == id.number && Objects.equals(matchId, id.matchId);
    }
    @Override public int hashCode() { return Objects.hash(matchId, cycle, number); }
}
