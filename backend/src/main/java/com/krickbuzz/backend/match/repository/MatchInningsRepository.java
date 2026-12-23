package com.krickbuzz.backend.match.repository;

import java.util.List;
import java.util.Optional;
import com.krickbuzz.backend.match.entity.InningsId;
import com.krickbuzz.backend.match.entity.MatchInnings;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads and writes innings scores and batter positions. */
public interface MatchInningsRepository extends JpaRepository<MatchInnings, InningsId> {
    /** Finds the innings currently receiving deliveries. */
    Optional<MatchInnings> findByMatchIdAndCycleAndStatus(String matchId, int cycle, String status);
    /** Returns the current innings for a match card. */
    Optional<MatchInnings> findFirstByMatchIdAndCycleOrderByNumberDesc(String matchId, int cycle);
    /** Returns innings in batting order for a completed summary. */
    List<MatchInnings> findAllByMatchIdAndCycleOrderByNumber(String matchId, int cycle);
}
