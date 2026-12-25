package com.krickbuzz.backend.auth.controller;

import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.LoginRequest;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.dto.SignupPendingResponse;
import com.krickbuzz.backend.auth.dto.VerifyEmailRequest;
import com.krickbuzz.backend.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    /** Starts FAN signup and sends an email verification link. */
    @PostMapping("/signup")
    public ResponseEntity<SignupPendingResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(auth.signup(request));
    }

    /** Activates a FAN account after the inbox owner opens the link. */
    @PostMapping("/verify-email")
    public AuthResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return auth.verifyEmail(request.token());
    }

    /** Authenticates an existing account. */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }
}
