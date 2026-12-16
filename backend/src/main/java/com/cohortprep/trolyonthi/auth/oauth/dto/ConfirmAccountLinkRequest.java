package com.cohortprep.trolyonthi.auth.oauth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmAccountLinkRequest(
        @NotBlank(message = "Thiếu mã phiên liên kết tài khoản.")
        String linkToken,

        @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại để xác minh quyền sở hữu tài khoản.")
        @Size(max = 72, message = "Mật khẩu không hợp lệ.")
        String password
) {
}
