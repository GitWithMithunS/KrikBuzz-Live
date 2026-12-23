package com.krickbuzz.backend.ai.exception;

import com.krickbuzz.backend.common.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class AiExceptionHandler {
    /** Returns a temporary-unavailable response when safe AI fallback is impossible. */
    @ExceptionHandler(AiUnavailableException.class)
    ResponseEntity<ApiError> unavailable(AiUnavailableException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of("AI_UNAVAILABLE", error.getMessage()));
    }
}
