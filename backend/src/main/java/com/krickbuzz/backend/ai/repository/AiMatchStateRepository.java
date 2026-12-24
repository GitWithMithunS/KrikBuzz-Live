package com.krickbuzz.backend.ai.repository;

import java.util.Optional;
import com.krickbuzz.backend.ai.entity.AiMatchState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Stores the durable discovery and completion cursors. */
public interface AiMatchStateRepository extends JpaRepository<AiMatchState, String> {
    /** Creates the demo cursor once after the match identity exists. */
    @Modifying @Query(value = "INSERT IGNORE INTO ai_match_state(match_id,last_discovered_seq,last_event_seq) VALUES (:matchId,0,0)", nativeQuery = true)
    void ensure(String matchId);
    /** Serializes cursor advances through transaction commit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AiMatchState s where s.matchId = :matchId")
    Optional<AiMatchState> lock(String matchId);
}
