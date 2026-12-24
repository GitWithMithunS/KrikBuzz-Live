package com.krickbuzz.backend.chat.entity;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

/** Accepted, persisted fan message. */
@Entity @Table(name = "chat_messages")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage {
    @Id private UUID id;
    @Column(name = "match_id", nullable = false, length = 40) private String matchId;
    @Column(nullable = false) private int cycle;
    @Column(nullable = false) private long seq;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 500) private String text;
    @Column(name = "moderation_state", nullable = false, length = 16) private String moderationState;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    /** Creates a durable accepted message with its assigned room sequence. */
    public ChatMessage(String matchId, int cycle, long seq, UUID userId, String text, Instant createdAt) {
        this.id = UUID.randomUUID(); this.matchId = matchId; this.cycle = cycle;
        this.seq = seq; this.userId = userId; this.text = text;
        this.moderationState = "ACCEPTED"; this.createdAt = createdAt;
    }
}
