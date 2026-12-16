package com.cohortprep.trolyonthi.auth.oauth.dto;

import java.time.Instant;

public record LinkChallengeInfoResponse(
        String provider,
        String email,
        String googleEmail,
        boolean targetEmailVerified,
        Instant expiresAt,
        String message
) {
}
