package com.krickbuzz.backend.chat.repository;

import java.util.Optional;
import com.krickbuzz.backend.chat.entity.ChatRoomState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Stores and locks each room's committed sequence cursor. */
public interface ChatRoomRepository extends JpaRepository<ChatRoomState, String> {
    /** Creates a room once, including when concurrent requests arrive first. */
    @Modifying @Query(value = "INSERT IGNORE INTO chat_room_state(match_id,last_seq) VALUES (:matchId,0)", nativeQuery = true)
    void ensureRoom(String matchId);
    /** Serializes sequence assignment until the transaction commits. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChatRoomState r where r.matchId = :matchId")
    Optional<ChatRoomState> lockRoom(String matchId);
}
