package com.krickbuzz.backend.chat.service;

import java.time.Instant;
import java.util.UUID;
import com.krickbuzz.backend.auth.dto.UserView;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.chat.dto.ChatMessageView;
import com.krickbuzz.backend.chat.entity.ChatMessage;
import com.krickbuzz.backend.chat.entity.ChatRoomState;
import com.krickbuzz.backend.chat.repository.ChatRepository;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Commits accepted messages and enforces the user window under a row lock. */
@Service
public class ChatWriter {
    public record ChatCommitted(String matchId, long seq) {}
    public static class RateLimited extends RuntimeException {}

    private final AuthService auth;
    private final MatchService matches;
    private final ChatRepository repository;
    private final ApplicationEventPublisher events;

    public ChatWriter(AuthService auth, MatchService matches, ChatRepository repository,
                      ApplicationEventPublisher events) {
        this.auth = auth; this.matches = matches; this.repository = repository; this.events = events;
    }

    /** Serializes a user's posts, checks the rolling limit, and schedules an after-commit wakeup. */
    @Transactional
    public ChatMessageView write(String matchId, UUID userId, String text) {
        UserView author = auth.lockChatAuthor(userId);
        Instant now = Instant.now();
        if (repository.acceptedSince(userId, now.minusSeconds(10)) >= 5) throw new RateLimited();
        ChatRoomState room = repository.lockRoom(matchId);
        int cycle = matches.currentCycle(matchId);
        ChatMessage saved = repository.save(new ChatMessage(matchId, cycle, room.nextSequence(), userId, text, now));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** Wakes room subscribers only after the message is durable. */
            @Override public void afterCommit() { events.publishEvent(new ChatCommitted(matchId, saved.getSeq())); }
        });
        return ChatMessageView.from(saved, author.name());
    }
}
