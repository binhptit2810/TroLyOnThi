package com.cohortprep.trolyonthi.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Vui lòng nhập tên hiển thị.")
        @Size(min = 2, max = 120, message = "Tên hiển thị phải từ 2 đến 120 ký tự.")
        String displayName,

        @NotBlank(message = "Vui lòng nhập email.")
        @Email(message = "Email không đúng định dạng.")
        @Size(max = 255, message = "Email không được vượt quá 255 ký tự.")
        String email,

        @NotBlank(message = "Vui lòng nhập mật khẩu.")
        @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự.")
        String password,
        String policyVersion
) {
    public RegisterRequest {
        displayName = displayName != null ? displayName.trim() : null;
        email = email != null ? email.trim() : null;
    }
}
