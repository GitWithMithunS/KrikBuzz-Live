package com.krickbuzz.backend.auth.repository;

import java.util.Optional;
import java.util.UUID;
import com.krickbuzz.backend.auth.entity.PendingSignup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Locates and locks one unverified registration at a time. */
public interface PendingSignupRepository extends JpaRepository<PendingSignup, UUID> {
    Optional<PendingSignup> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PendingSignup p where p.tokenHash = :hash")
    Optional<PendingSignup> lockByTokenHash(@Param("hash") String hash);
}
