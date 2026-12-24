package com.krickbuzz.backend.chat.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import com.krickbuzz.backend.ai.service.AiServices;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.chat.dto.ChatMessageView;
import com.krickbuzz.backend.chat.dto.ChatResponse;
import com.krickbuzz.backend.chat.entity.ChatMessage;
import com.krickbuzz.backend.chat.repository.ChatRepository;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Validates the room and moderates text before any chat persistence. */
@Service
public class ChatService {
    public static class Rejected extends RuntimeException {}
    private final MatchService matches;
    private final AiServices ai;
    private final ChatWriter writer;
    private final ChatRepository repository;
    private final AuthService auth;

    public ChatService(MatchService matches, AiServices ai, ChatWriter writer, ChatRepository repository,
                       AuthService auth) {
        this.matches = matches; this.ai = ai; this.writer = writer; this.repository = repository; this.auth = auth;
    }

    /** Moderates trimmed text before the transactional rate and persistence gate. */
    public ChatResponse submit(String matchId, UUID userId, String text) {
        matches.requireMatch(matchId);
        String trimmed = text.trim();
        if (trimmed.isEmpty()) throw new IllegalArgumentException("Message cannot be blank");
        if (ai.moderate(trimmed) != AiServices.Moderation.ALLOW) throw new Rejected();
        return new ChatResponse(writer.write(matchId, userId, trimmed));
    }

    /** Reads the committed room cursor after verifying the match. */
    @Transactional(readOnly = true)
    public long highWater(String matchId) {
        matches.requireMatch(matchId);
        return repository.highWater(matchId);
    }

    /** Returns safe public messages for ordered socket replay. */
    @Transactional(readOnly = true)
    public List<ChatMessageView> after(String matchId, long since, int limit) {
        List<ChatMessage> messages = repository.after(matchId, since, limit);
        Set<UUID> ids = messages.stream().map(ChatMessage::getUserId).collect(Collectors.toSet());
        Map<UUID, String> names = auth.displayNames(ids);
        return messages.stream().map(message -> ChatMessageView.from(message,
                names.getOrDefault(message.getUserId(), "Former fan"))).toList();
    }
}
