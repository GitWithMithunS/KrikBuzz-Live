package com.krickbuzz.backend.match.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Named player in a single match cycle. */
@Entity @Table(name = "players")
@Getter @Setter @NoArgsConstructor
public class MatchPlayer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "match_id", nullable = false, length = 40) private String matchId;
    private int cycle;
    @Column(nullable = false, length = 80) private String team;
    @Column(name = "display_name", nullable = false, length = 80) private String displayName;
    @Column(name = "batting_position", nullable = false) private int battingPosition;

    public MatchPlayer(String matchId, int cycle, String team, String displayName, int battingPosition) {
        this.matchId = matchId; this.cycle = cycle; this.team = team;
        this.displayName = displayName; this.battingPosition = battingPosition;
    }
}
