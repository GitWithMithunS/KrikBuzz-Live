package com.krickbuzz.backend.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.LoginRequest;
import com.krickbuzz.backend.auth.dto.SignupRequest;
import com.krickbuzz.backend.auth.dto.SignupPendingResponse;
import com.krickbuzz.backend.auth.dto.UserView;
import com.krickbuzz.backend.auth.entity.UserAccount;
import com.krickbuzz.backend.auth.repository.UserRepository;
import com.krickbuzz.backend.auth.entity.PendingSignup;
import com.krickbuzz.backend.auth.repository.PendingSignupRepository;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom random = new SecureRandom();
    private final UserRepository users;
    private final PendingSignupRepository pending;
    private final VerificationMailer mailer;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final Duration ttl;

    public AuthService(UserRepository users, PendingSignupRepository pending, VerificationMailer mailer,
                       PasswordEncoder passwords, JwtEncoder encoder,
                       @Value("${app.jwt.ttl}") Duration ttl) {
        this.users = users;
        this.pending = pending;
        this.mailer = mailer;
        this.passwords = passwords;
        this.encoder = encoder;
        this.ttl = ttl;
    }

    /** Sends a single-use link without creating an active account or JWT. */
    @Transactional
    public SignupPendingResponse signup(SignupRequest input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new DuplicateEmailException();
        Instant now = Instant.now();
        PendingSignup existing = pending.findByEmail(email).orElse(null);
        if (existing != null && existing.getCreatedAt().isAfter(now.minusSeconds(60))) throw new SignupRateLimitedException();
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = HexFormat.of().formatHex(secret);
        String hash = tokenHash(token);
        String passwordHash = passwords.encode(input.password());
        if (existing == null) pending.save(new PendingSignup(email, passwordHash, input.name().trim(), hash, now));
        else existing.renew(passwordHash, input.name().trim(), hash, now);
        mailer.send(email, token);
        return new SignupPendingResponse("Check your email for a verification link. It expires in 30 minutes.");
    }

    /** Consumes a valid link and activates its FAN account exactly once. */
    @Transactional
    public AuthResponse verifyEmail(String token) {
        if (token == null || !token.matches("[0-9a-fA-F]{64}")) {
            log.warn("Email verification rejected: malformed token");
            throw new InvalidVerificationException();
        }
        PendingSignup registration = pending.lockByTokenHash(tokenHash(token.toLowerCase(Locale.ROOT)))
                .orElseThrow(() -> {
                    log.warn("Email verification rejected: token not found or already used");
                    return new InvalidVerificationException();
                });
        if (!registration.getExpiresAt().isAfter(Instant.now())) {
            log.warn("Email verification rejected: expired token");
            throw new InvalidVerificationException();
        }
        if (users.existsByEmail(registration.getEmail())) throw new DuplicateEmailException();
        UserAccount user = users.saveAndFlush(new UserAccount(registration.getEmail(),
                registration.getPasswordHash(), registration.getDisplayName()));
        pending.delete(registration);
        pending.flush();
        return response(user);
    }

    /** Hashes the random token so the usable link is never stored in MySQL. */
    private String tokenHash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException error) { throw new IllegalStateException("SHA-256 unavailable", error); }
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
    public static class InvalidVerificationException extends RuntimeException {}
    public static class SignupRateLimitedException extends RuntimeException {}
}
