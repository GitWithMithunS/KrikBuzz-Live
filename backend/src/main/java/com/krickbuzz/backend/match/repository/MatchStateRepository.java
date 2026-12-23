package com.krickbuzz.backend.match.repository;

import java.util.Optional;
import com.krickbuzz.backend.match.entity.MatchState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Stores the match-wide sequence cursor and serializes simulation ticks. */
public interface MatchStateRepository extends JpaRepository<MatchState, String> {
    /** Creates the public demo identity atomically when it does not exist. */
    @Modifying @Query(value = "INSERT IGNORE INTO match_state(id,last_seq,current_cycle) VALUES ('demo',0,0)", nativeQuery = true)
    void ensureDemo();

    /** Locks the cursor until the service transaction commits. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from MatchState s where s.id = :id")
    Optional<MatchState> lockById(@Param("id") String id);
}
