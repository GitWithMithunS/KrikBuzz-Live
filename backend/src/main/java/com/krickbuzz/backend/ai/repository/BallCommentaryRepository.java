package com.krickbuzz.backend.ai.repository;

import java.time.Instant;
import java.util.List;
import com.krickbuzz.backend.ai.entity.BallCommentary;
import com.krickbuzz.backend.ai.entity.CommentaryId;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Claims jobs and reads committed commentary in completion order. */
public interface BallCommentaryRepository extends JpaRepository<BallCommentary, CommentaryId> {
    /** Finds a bounded oldest pending batch. */
    List<BallCommentary> findByMatchIdAndStatusOrderBySeqAsc(String matchId, String status, Pageable page);
    /** Claims one job exactly once across concurrent workers. */
    @Modifying @Query("update BallCommentary c set c.status = 'RUNNING', c.claimedAt = :now "
            + "where c.matchId = :matchId and c.seq = :seq and c.status = 'PENDING'")
    int claim(String matchId, long seq, Instant now);
    /** Returns abandoned claims to the pending queue after a worker crash. */
    @Modifying @Query("update BallCommentary c set c.status = 'PENDING', c.claimedAt = null "
            + "where c.matchId = :matchId and c.status = 'RUNNING' and c.claimedAt < :cutoff")
    int recover(String matchId, Instant cutoff);
    /** Replays a bounded batch in durable completion order. */
    List<BallCommentary> findByMatchIdAndStatusAndEventSeqGreaterThanOrderByEventSeqAsc(
            String matchId, String status, long since, Pageable page);
}
