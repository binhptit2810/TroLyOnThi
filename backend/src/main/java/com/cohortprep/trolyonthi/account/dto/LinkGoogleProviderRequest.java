package com.cohortprep.trolyonthi.account.dto;

import jakarta.validation.constraints.NotBlank;

public record LinkGoogleProviderRequest(
        @NotBlank(message = "Thiếu mã xác thực Google ID Token.")
        String idToken,

        String currentPassword
) {
}
