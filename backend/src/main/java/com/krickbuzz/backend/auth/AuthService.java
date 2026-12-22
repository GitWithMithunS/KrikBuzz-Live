package com.krickbuzz.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final Duration ttl;

    public AuthService(UserRepository users, PasswordEncoder passwords, JwtEncoder encoder,
                       @Value("${app.jwt.ttl}") Duration ttl) {
        this.users = users;
        this.passwords = passwords;
        this.encoder = encoder;
        this.ttl = ttl;
    }

    @Transactional
    public AuthDtos.AuthResponse signup(AuthDtos.SignupRequest input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new DuplicateEmailException();
        UserAccount user = users.saveAndFlush(new UserAccount(email, passwords.encode(input.password()), input.name().trim()));
        return response(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        UserAccount user = users.findByEmail(email).orElseThrow(InvalidCredentialsException::new);
        if (!passwords.matches(input.password(), user.getPasswordHash())) throw new InvalidCredentialsException();
        return response(user);
    }

    private AuthDtos.AuthResponse response(UserAccount user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.getId().toString()).issuedAt(now)
                .expiresAt(now.plus(ttl)).claim("role", user.getRole().name()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthDtos.AuthResponse(token, AuthDtos.UserView.from(user));
    }

    public static class DuplicateEmailException extends RuntimeException {}
    public static class InvalidCredentialsException extends RuntimeException {}
}
