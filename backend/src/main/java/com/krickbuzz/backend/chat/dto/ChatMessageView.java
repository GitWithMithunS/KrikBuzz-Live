package com.krickbuzz.backend.chat.dto;

import java.time.Instant;
import com.krickbuzz.backend.chat.entity.ChatMessage;

/** Persisted message shape shared by REST and WebSocket. */
public record ChatMessageView(String id, String matchId, int cycle, long seq, String text,
                              Instant createdAt, ChatUser user) {
    /** Hides entity details and supplies the author's public display name. */
    public static ChatMessageView from(ChatMessage message, String name) {
        return new ChatMessageView(message.getId().toString(), message.getMatchId(), message.getCycle(),
                message.getSeq(), message.getText(), message.getCreatedAt(),
                new ChatUser(message.getUserId(), name));
    }
}
