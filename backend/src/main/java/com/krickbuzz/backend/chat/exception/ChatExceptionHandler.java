package com.krickbuzz.backend.chat.exception;

import com.krickbuzz.backend.chat.service.ChatService;
import com.krickbuzz.backend.chat.service.ChatWriter;
import com.krickbuzz.backend.common.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps chat moderation and rate decisions to stable HTTP errors. */
@RestControllerAdvice
public class ChatExceptionHandler {
    /** Reports blocked abuse without retaining or publishing it. */
    @ExceptionHandler(ChatService.Rejected.class)
    ResponseEntity<ApiError> rejected(ChatService.Rejected error) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ApiError.of("CHAT_REJECTED", "Message was rejected by moderation"));
    }
    /** Reports the sixth accepted submission in a rolling ten-second window. */
    @ExceptionHandler(ChatWriter.RateLimited.class)
    ResponseEntity<ApiError> rateLimited(ChatWriter.RateLimited error) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(ApiError.of("CHAT_RATE_LIMITED", "Too many messages; try again shortly"));
    }
}
