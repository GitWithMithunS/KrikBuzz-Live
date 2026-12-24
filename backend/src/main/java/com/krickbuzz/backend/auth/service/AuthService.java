package com.krickbuzz.backend.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.LoginRequest;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.dto.UserView;
import com.krickbuzz.backend.auth.entity.UserAccount;
import com.krickbuzz.backend.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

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

    /** Creates a FAN account and issues its bearer token. */
    @Transactional
    public AuthResponse signup(SignupRequest input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new DuplicateEmailException();
        UserAccount user = users.saveAndFlush(new UserAccount(email, passwords.encode(input.password()), input.name().trim()));
        return response(user);
    }

    /** Validates credentials and issues a bearer token. */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        UserAccount user = users.findByEmail(email).orElseThrow(InvalidCredentialsException::new);
        if (!passwords.matches(input.password(), user.getPasswordHash())) throw new InvalidCredentialsException();
        return response(user);
    }

    /** Builds the signed JWT and safe response view. */
    private AuthResponse response(UserAccount user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.getId().toString()).issuedAt(now)
                .expiresAt(now.plus(ttl)).claim("role", user.getRole().name()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthResponse(token, UserView.from(user));
    }

    /** Supplies public display names to another module without exposing auth storage. */
    @Transactional(readOnly = true)
    public Map<UUID, String> displayNames(Set<UUID> ids) {
        return users.findAllById(ids).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getDisplayName));
    }

    /** Locks an account within the caller's transaction and returns its public identity. */
    @Transactional(propagation = Propagation.MANDATORY)
    public UserView lockChatAuthor(UUID id) {
        return UserView.from(users.lockById(id).orElseThrow(() -> new IllegalArgumentException("Unknown user")));
    }

    public static class DuplicateEmailException extends RuntimeException {}
    public static class InvalidCredentialsException extends RuntimeException {}
}
