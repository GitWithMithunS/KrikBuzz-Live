package com.krickbuzz.backend.match.repository;

import java.util.List;
import com.krickbuzz.backend.match.entity.PlayerMatchSummary;
import com.krickbuzz.backend.match.entity.PlayerSummaryId;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores per-player totals within a match cycle. */
public interface PlayerSummaryRepository extends JpaRepository<PlayerMatchSummary, PlayerSummaryId> {
    /** Reads all persisted player totals for one scorecard. */
    List<PlayerMatchSummary> findAllByMatchIdAndCycle(String matchId, int cycle);
}
