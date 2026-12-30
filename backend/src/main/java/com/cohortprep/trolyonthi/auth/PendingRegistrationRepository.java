package com.cohortprep.trolyonthi.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, Long> {

    Optional<PendingRegistration> findByEmail(String email);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<PendingRegistration> findLockedByEmail(String email);

    boolean existsByEmail(String email);

    void deleteByEmail(String email);

    long deleteByExpiresAtBefore(Instant cutoff);
}
