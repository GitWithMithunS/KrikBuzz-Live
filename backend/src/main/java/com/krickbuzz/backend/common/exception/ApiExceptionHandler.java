package com.krickbuzz.backend.common.exception;

import com.krickbuzz.backend.common.dto.ApiError;
import com.krickbuzz.backend.auth.service.AuthService;
import com.krickbuzz.backend.auth.service.VerificationMailer;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.push.service.PushSubscriptionService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    /** Reports that background notifications need server VAPID configuration. */
    @ExceptionHandler(PushSubscriptionService.PushUnavailable.class)
    ResponseEntity<ApiError> pushUnavailable(PushSubscriptionService.PushUnavailable error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of("PUSH_UNAVAILABLE", "Background notifications are not configured"));
    }
    /** Maps an unknown match or cycle to 404. */
    @ExceptionHandler(MatchService.MatchNotFound.class)
    ResponseEntity<ApiError> missingMatch(MatchService.MatchNotFound error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("MATCH_NOT_FOUND", "Match or cycle not found"));
    }

    /** Rejects summary reads before a cycle completes. */
    @ExceptionHandler(MatchService.CycleNotComplete.class)
    ResponseEntity<ApiError> incomplete(MatchService.CycleNotComplete error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("CYCLE_NOT_COMPLETE", "Match cycle is not complete"));
    }

    /** Maps invalid request values to 400. */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> argument(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(ApiError.of("INVALID_REQUEST", error.getMessage()));
    }

    /** Maps malformed path or query parameter types to 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> argumentType(MethodArgumentTypeMismatchException error) {
        return ResponseEntity.badRequest().body(ApiError.of("INVALID_REQUEST", "Invalid request parameter"));
    }
    /** Maps bean validation failures to 400. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException error) {
        return ResponseEntity.badRequest().body(ApiError.of("VALIDATION_ERROR", "Invalid request"));
    }

    /** Reports an existing account during signup. */
    @ExceptionHandler(AuthService.DuplicateEmailException.class)
    ResponseEntity<ApiError> duplicate(AuthService.DuplicateEmailException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("EMAIL_EXISTS", "Email already registered"));
    }

    /** Reports a storage constraint conflict. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> conflict(DataIntegrityViolationException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of("CONFLICT", "Resource already exists"));
    }

    /** Rejects invalid login credentials. */
    @ExceptionHandler(AuthService.InvalidCredentialsException.class)
    ResponseEntity<ApiError> credentials(AuthService.InvalidCredentialsException error) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("INVALID_CREDENTIALS", "Invalid credentials"));
    }

    /** Rejects expired, invalid or already used email links. */
    @ExceptionHandler(AuthService.InvalidVerificationException.class)
    ResponseEntity<ApiError> invalidVerification(AuthService.InvalidVerificationException error) {
        return ResponseEntity.badRequest().body(ApiError.of("INVALID_VERIFICATION", "Verification link is invalid or expired"));
    }

    /** Limits repeat verification emails for the same address. */
    @ExceptionHandler(AuthService.SignupRateLimitedException.class)
    ResponseEntity<ApiError> signupRateLimited(AuthService.SignupRateLimitedException error) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ApiError.of("SIGNUP_RATE_LIMITED", "Wait a minute before requesting another link"));
    }

    /** Reports an unavailable SMTP sender without creating an account. */
    @ExceptionHandler(VerificationMailer.MailUnavailableException.class)
    ResponseEntity<ApiError> mailUnavailable(VerificationMailer.MailUnavailableException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiError.of("EMAIL_UNAVAILABLE", "Verification email is temporarily unavailable"));
    }
}
