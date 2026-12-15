package com.cohortprep.trolyonthi.auth.dto;

public record OtpDispatchResponse(
        String message,
        int cooldownSeconds,
        int expiresInSeconds
) {
}
