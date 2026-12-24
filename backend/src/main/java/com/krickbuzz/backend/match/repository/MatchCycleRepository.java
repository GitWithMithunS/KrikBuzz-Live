package com.krickbuzz.backend.match.repository;

import java.util.List;
import java.util.Optional;
import com.krickbuzz.backend.match.entity.CycleId;
import com.krickbuzz.backend.match.entity.MatchCycle;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads and writes the preserved match cycles. */
public interface MatchCycleRepository extends JpaRepository<MatchCycle, CycleId> {
    /** Returns newest cycles first for history browsing. */
    List<MatchCycle> findAllByMatchIdOrderByCycleDesc(String matchId);
    /** Finds the latest stored completed cycle for historical questions. */
    Optional<MatchCycle> findFirstByMatchIdAndStatusOrderByCycleDesc(String matchId, String status);
}
