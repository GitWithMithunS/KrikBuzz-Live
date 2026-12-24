package com.krickbuzz.backend.chat.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.krickbuzz.backend.chat.entity.ChatMessage;
import com.krickbuzz.backend.chat.entity.ChatRoomState;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/** Coordinates chat JPA repositories without owning moderation rules. */
@Repository
public class ChatRepository {
    private final ChatRoomRepository rooms;
    private final ChatMessageRepository messages;

    public ChatRepository(ChatRoomRepository rooms, ChatMessageRepository messages) {
        this.rooms = rooms; this.messages = messages;
    }

    /** Creates and locks a match room before assigning a sequence. */
    public ChatRoomState lockRoom(String matchId) {
        rooms.ensureRoom(matchId);
        return rooms.lockRoom(matchId).orElseThrow();
    }
    /** Reads the last committed room sequence. */
    public long highWater(String matchId) {
        return rooms.findById(matchId).map(ChatRoomState::getLastSeq).orElse(0L);
    }
    /** Counts accepted messages after the window cutoff. */
    public long acceptedSince(UUID userId, Instant cutoff) {
        return messages.countByUserIdAndCreatedAtAfter(userId, cutoff);
    }
    /** Persists an accepted message before publication. */
    public ChatMessage save(ChatMessage message) { return messages.saveAndFlush(message); }
    /** Replays a bounded ordered message batch. */
    public List<ChatMessage> after(String matchId, long since, int limit) {
        return messages.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since, PageRequest.of(0, limit));
    }
}
