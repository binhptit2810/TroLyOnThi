package com.cohortprep.trolyonthi.admin.dto;

import com.cohortprep.trolyonthi.users.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "Trạng thái tài khoản không được để trống.")
        UserStatus status
) {
}
