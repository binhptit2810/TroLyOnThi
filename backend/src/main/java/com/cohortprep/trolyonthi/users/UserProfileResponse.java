package com.cohortprep.trolyonthi.users;

import java.util.List;

public record UserProfileResponse(
        Long id,
        String email,
        String displayName,
        String avatarUrl,
        UserRole role,
        UserStatus status,
        boolean emailVerified,
        boolean hasPassword,
        List<String> linkedProviders
) {
    public static UserProfileResponse from(User user, List<AuthProvider> providers) {
        List<String> providerNames = providers.stream()
                .map(p -> p.getProvider().name())
                .distinct()
                .toList();
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getStatus(),
                user.isEmailVerified(),
                user.hasPassword(),
                providerNames
        );
    }

    public static UserProfileResponse from(User user) {
        List<String> fallback = user.hasPassword() ? List.of(AuthProviderType.LOCAL.name()) : List.of();
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getStatus(),
                user.isEmailVerified(),
                user.hasPassword(),
                fallback
        );
    }

    public static UserProfileResponse pendingRegistration(String email, String displayName) {
        return new UserProfileResponse(
                null,
                email,
                displayName,
                null,
                UserRole.STUDENT,
                UserStatus.ACTIVE,
                false,
                true,
                List.of(AuthProviderType.LOCAL.name())
        );
    }
}
