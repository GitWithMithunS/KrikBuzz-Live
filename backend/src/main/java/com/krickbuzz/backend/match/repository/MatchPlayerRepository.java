package com.krickbuzz.backend.match.repository;

import java.util.List;
import java.util.Optional;
import com.krickbuzz.backend.match.entity.MatchPlayer;
import org.springframework.data.jpa.repository.JpaRepository;

/** Resolves the cycle roster and ordered player summaries. */
public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, Long> {
    /** Resolves a batting-position number within one team. */
    Optional<MatchPlayer> findByMatchIdAndCycleAndTeamAndBattingPosition(String matchId, int cycle, String team, int position);
    /** Returns players in stable team and batting order. */
    List<MatchPlayer> findAllByMatchIdAndCycleOrderByTeamAscBattingPositionAsc(String matchId, int cycle);
}
