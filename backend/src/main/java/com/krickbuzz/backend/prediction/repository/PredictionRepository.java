package com.krickbuzz.backend.prediction.repository;

import java.util.List;
import java.util.UUID;
import com.krickbuzz.backend.prediction.entity.Prediction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Persists unique over predictions and locks pending outcomes for settlement. */
public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    /** Detects a user's duplicate target within a match cycle. */
    boolean existsByUserIdAndMatchIdAndCycleAndInningsNumberAndOverNumber(
            UUID userId, String matchId, int cycle, int inningsNumber, int overNumber);

    /** Lists all entries that participate in the match leaderboard. */
    List<Prediction> findAllByMatchId(String matchId);

    /** Locks unscored rows so concurrent reconciliation cannot award points twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Prediction p where p.status = 'OPEN' order by p.submittedAt, p.id")
    List<Prediction> lockOpen();
}
