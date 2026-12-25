package com.krickbuzz.backend.auth;

import java.util.UUID;
import com.krickbuzz.backend.auth.dto.AuthResponse;
import com.krickbuzz.backend.auth.dto.LoginRequest;
import com.krickbuzz.backend.auth.entity.UserAccount;
import com.krickbuzz.backend.auth.repository.UserRepository;
import com.krickbuzz.backend.auth.service.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Creates verified fixture accounts for tests unrelated to signup. */
public final class TestFanFactory {
    private TestFanFactory() {}

    /** Persists a test FAN and obtains its normal signed login response. */
    public static AuthResponse create(String prefix, AuthService auth, UserRepository users, PasswordEncoder passwords) {
        String email = prefix + UUID.randomUUID() + "@example.test";
        String password = "Password123!";
        users.saveAndFlush(new UserAccount(email, passwords.encode(password), "Test Fan"));
        return auth.login(new LoginRequest(email, password));
    }
}
