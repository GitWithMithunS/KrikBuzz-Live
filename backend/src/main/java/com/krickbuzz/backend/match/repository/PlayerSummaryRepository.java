package com.krickbuzz.backend.match.repository;

import com.krickbuzz.backend.match.entity.PlayerMatchSummary;
import com.krickbuzz.backend.match.entity.PlayerSummaryId;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores per-player totals within a match cycle. */
public interface PlayerSummaryRepository extends JpaRepository<PlayerMatchSummary, PlayerSummaryId> {}
