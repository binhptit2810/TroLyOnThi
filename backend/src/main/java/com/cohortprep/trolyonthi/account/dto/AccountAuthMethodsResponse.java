package com.cohortprep.trolyonthi.account.dto;

import java.time.Instant;
import java.util.List;

public record AccountAuthMethodsResponse(
        Long userId,
        String email,
        String displayName,
        String avatarUrl,
        boolean emailVerified,
        boolean hasPassword,
        boolean googleLinked,
        String googleEmail,
        boolean googleEnabled,
        boolean canUnlinkGoogle,
        List<AuthMethodItem> providers
) {
    public record AuthMethodItem(
            String provider,
            String email,
            Instant linkedAt
    ) {
    }
}
