package com.cohortprep.trolyonthi.cohorts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record JoinCohortRequest(
        @NotBlank(message = "Vui lòng nhập mã lớp học phần.")
        @Size(min = 4, max = 16, message = "Mã lớp phải từ 4 đến 16 ký tự.")
        String joinCode
) {
    public JoinCohortRequest {
        joinCode = joinCode != null ? joinCode.trim().toUpperCase(Locale.ROOT) : null;
    }
}
