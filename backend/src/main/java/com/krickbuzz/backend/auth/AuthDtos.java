package com.krickbuzz.backend.auth;

import java.util.UUID;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record SignupRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 100) String name) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record UserView(UUID id, String email, String name, UserAccount.Role role) {
        static UserView from(UserAccount user) {
            return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
        }
    }
    public record AuthResponse(String token, UserView user) {}
}
