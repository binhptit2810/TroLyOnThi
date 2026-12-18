package com.cohortprep.trolyonthi.admin.dto;

import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserStatus;
import java.time.Instant;

public record AdminUserSummaryResponse(
        Long id,
        String email,
        String displayName,
        UserRole role,
        UserStatus status,
        String lockReason,
        boolean emailVerified,
        long courseCount,
        long cohortCount,
        Instant createdAt
) {
    public static AdminUserSummaryResponse from(User user, long courseCount, long cohortCount) {
        return new AdminUserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getStatus(),
                user.getLockReason(),
                user.isEmailVerified(),
                courseCount,
                cohortCount,
                user.getCreatedAt()
        );
    }
}
