package com.cohortprep.trolyonthi.auth.oauth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthAuthorizationRequestRepository extends JpaRepository<OAuthAuthorizationRequest, Long> {

    Optional<OAuthAuthorizationRequest> findByStateHash(String stateHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE OAuthAuthorizationRequest r SET r.consumedAt = :now WHERE r.id = :id AND r.consumedAt IS NULL")
    int markConsumedIfUnused(@Param("id") Long id, @Param("now") Instant now);
}
