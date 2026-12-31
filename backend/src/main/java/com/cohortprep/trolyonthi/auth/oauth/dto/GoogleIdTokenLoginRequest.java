package com.cohortprep.trolyonthi.auth.oauth.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleIdTokenLoginRequest(
        @NotBlank(message = "Thiếu mã xác thực Google ID Token.")
        String idToken,
        String policyVersion
) {
}
