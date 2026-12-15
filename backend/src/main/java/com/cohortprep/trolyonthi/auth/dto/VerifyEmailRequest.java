package com.cohortprep.trolyonthi.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyEmailRequest(
        @NotBlank(message = "Vui lòng nhập email.")
        @Email(message = "Định dạng email không hợp lệ.")
        String email,

        @NotBlank(message = "Vui lòng nhập mã OTP gồm 6 chữ số.")
        @Pattern(regexp = "^\\d{6}$", message = "Mã OTP phải gồm đúng 6 chữ số.")
        String otp
) {
}
