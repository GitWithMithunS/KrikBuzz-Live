package com.krickbuzz.backend.match.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Match-wide sequence and current-cycle cursor. */
@Entity @Table(name = "match_state")
@Getter @Setter @NoArgsConstructor
public class MatchState {
    @Id @Column(length = 40) private String id;
    @Column(name = "last_seq", nullable = false) private long lastSeq;
    @Column(name = "current_cycle", nullable = false) private int currentCycle;

    public MatchState(String id) { this.id = id; }
}
