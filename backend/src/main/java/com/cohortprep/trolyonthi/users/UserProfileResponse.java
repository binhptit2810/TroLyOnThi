package com.cohortprep.trolyonthi.users;

public record UserProfileResponse(
        Long id,
        String email,
        String displayName,
        UserRole role,
        UserStatus status,
        boolean emailVerified
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getStatus(),
                user.isEmailVerified()
        );
    }
}
