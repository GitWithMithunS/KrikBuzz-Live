package com.krickbuzz.backend.common;

import com.krickbuzz.backend.auth.AuthService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException error) {
        return ResponseEntity.badRequest().body(ApiError.of("VALIDATION_ERROR", "Invalid request"));
    }

    @ExceptionHandler(AuthService.DuplicateEmailException.class)
    ResponseEntity<ApiError> duplicate(AuthService.DuplicateEmailException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("EMAIL_EXISTS", "Email already registered"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> conflict(DataIntegrityViolationException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("CONFLICT", "Resource already exists"));
    }

    @ExceptionHandler(AuthService.InvalidCredentialsException.class)
    ResponseEntity<ApiError> credentials(AuthService.InvalidCredentialsException error) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("INVALID_CREDENTIALS", "Invalid credentials"));
    }
}
