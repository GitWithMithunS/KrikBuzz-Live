package com.krickbuzz.backend.chat.controller;

import java.util.UUID;
import com.krickbuzz.backend.chat.dto.ChatRequest;
import com.krickbuzz.backend.chat.dto.ChatResponse;
import com.krickbuzz.backend.chat.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated HTTP entry point for fan chat posts. */
@RestController @RequestMapping("/api/matches/{id}/chat")
public class ChatController {
    private final ChatService chat;
    public ChatController(ChatService chat) { this.chat = chat; }

    /** Moderates and persists one message before returning its public view. */
    @PostMapping
    public ResponseEntity<ChatResponse> submit(@PathVariable String id, @AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody ChatRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chat.submit(id, UUID.fromString(jwt.getSubject()), request.text()));
    }
}
