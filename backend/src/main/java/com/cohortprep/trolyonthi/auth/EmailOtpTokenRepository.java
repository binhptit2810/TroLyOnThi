package com.cohortprep.trolyonthi.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailOtpTokenRepository extends JpaRepository<EmailOtpToken, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailOtpToken> findTopByEmailAndPurposeOrderByCreatedAtDescIdDesc(String email, OtpPurpose purpose);

    List<EmailOtpToken> findByEmailAndPurposeAndConsumedAtIsNull(String email, OtpPurpose purpose);
}
