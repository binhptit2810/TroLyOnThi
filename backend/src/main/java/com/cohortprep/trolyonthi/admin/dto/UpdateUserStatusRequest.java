package com.cohortprep.trolyonthi.admin.dto;

import com.cohortprep.trolyonthi.users.UserStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUserStatusRequest(
        @NotNull(message = "Trạng thái tài khoản không được để trống.")
        UserStatus status,
        @Size(max = 500, message = "Lý do khóa không được vượt quá 500 ký tự.")
        String lockReason
) {
}
