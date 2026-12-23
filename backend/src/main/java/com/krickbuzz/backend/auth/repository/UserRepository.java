package com.krickbuzz.backend.auth.repository;

import java.util.Optional;
import java.util.UUID;
import com.krickbuzz.backend.auth.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

/** Finds account identities by their normalized email. */
public interface UserRepository extends JpaRepository<UserAccount, UUID> {
    /** Looks up an account for login. */
    Optional<UserAccount> findByEmail(String email);
    /** Checks signup uniqueness before insertion. */
    boolean existsByEmail(String email);
}
