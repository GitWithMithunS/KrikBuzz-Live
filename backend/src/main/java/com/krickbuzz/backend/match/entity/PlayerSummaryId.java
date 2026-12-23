package com.krickbuzz.backend.match.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite key for a player's totals in one match cycle. */
public class PlayerSummaryId implements Serializable {
    public String matchId;
    public int cycle;
    public long playerId;

    public PlayerSummaryId() {}
    public PlayerSummaryId(String matchId, int cycle, long playerId) {
        this.matchId = matchId; this.cycle = cycle; this.playerId = playerId;
    }
    @Override public boolean equals(Object other) {
        return other instanceof PlayerSummaryId id && cycle == id.cycle && playerId == id.playerId && Objects.equals(matchId, id.matchId);
    }
    @Override public int hashCode() { return Objects.hash(matchId, cycle, playerId); }
}
