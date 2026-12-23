package com.krickbuzz.backend.auth.dto;

import java.util.UUID;
import com.krickbuzz.backend.auth.entity.UserAccount;

/** Public account fields, excluding the password hash. */
public record UserView(UUID id, String email, String name, UserAccount.Role role) {
    /** Converts a stored account to its safe response shape. */
    public static UserView from(UserAccount user) {
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
