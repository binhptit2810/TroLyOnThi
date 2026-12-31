package com.cohortprep.trolyonthi.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Vui lòng nhập email.")
        @Email(message = "Email không đúng định dạng.")
        String email,

        @NotBlank(message = "Vui lòng nhập mật khẩu.")
        String password,
        @jakarta.validation.constraints.Size(max = 64) String code,
        @jakarta.validation.constraints.Size(max = 32768) String passkey
) {
    public LoginRequest {
        email = email != null ? email.trim() : null;
    }
}
