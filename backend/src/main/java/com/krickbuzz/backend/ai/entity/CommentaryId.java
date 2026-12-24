package com.krickbuzz.backend.ai.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite match and delivery identity for one commentary job. */
public class CommentaryId implements Serializable {
    private String matchId;
    private long seq;
    public CommentaryId() {}
    public CommentaryId(String matchId, long seq) { this.matchId = matchId; this.seq = seq; }
    /** Compares the complete delivery identity. */
    @Override public boolean equals(Object other) {
        return other instanceof CommentaryId id && seq == id.seq && Objects.equals(matchId, id.matchId);
    }
    /** Hashes both identity components. */
    @Override public int hashCode() { return Objects.hash(matchId, seq); }
}
