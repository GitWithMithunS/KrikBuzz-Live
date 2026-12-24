package com.krickbuzz.backend.auth.repository;

import java.util.Optional;
import java.util.UUID;
import com.krickbuzz.backend.auth.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

/** Finds account identities by their normalized email. */
public interface UserRepository extends JpaRepository<UserAccount, UUID> {
    /** Looks up an account for login. */
    Optional<UserAccount> findByEmail(String email);
    /** Checks signup uniqueness before insertion. */
    boolean existsByEmail(String email);
    /** Serializes one user's accepted chat submissions. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> lockById(UUID id);
}
