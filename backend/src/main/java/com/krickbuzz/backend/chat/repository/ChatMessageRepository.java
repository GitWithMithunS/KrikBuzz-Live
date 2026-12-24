package com.krickbuzz.backend.chat.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.krickbuzz.backend.chat.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Queries accepted messages for rate limits and ordered room replay. */
public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {
    /** Counts one user's accepted messages in the rolling window. */
    long countByUserIdAndCreatedAtAfter(UUID userId, Instant cutoff);
    /** Reads a bounded ordered batch after a client's cursor. */
    List<ChatMessage> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long since, Pageable page);
}
