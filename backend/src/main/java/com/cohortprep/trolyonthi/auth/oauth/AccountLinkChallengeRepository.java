package com.cohortprep.trolyonthi.auth.oauth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountLinkChallengeRepository extends JpaRepository<AccountLinkChallenge, Long> {

    Optional<AccountLinkChallenge> findByTokenHash(String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AccountLinkChallenge c SET c.consumedAt = :now WHERE c.id = :id AND c.consumedAt IS NULL")
    int markConsumedIfUnused(@Param("id") Long id, @Param("now") Instant now);
}
