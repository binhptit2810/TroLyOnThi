package com.cohortprep.trolyonthi.cohorts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;

public record JoinCohortRequest(
        @NotBlank(message = "Vui lòng nhập mã lớp học phần.")
        @Pattern(regexp = "[A-Z0-9]{6}", message = "Mã lớp phải gồm đúng 6 chữ cái hoặc chữ số.")
        String joinCode
) {
    public JoinCohortRequest {
        joinCode = joinCode != null ? joinCode.trim().toUpperCase(Locale.ROOT) : null;
    }
}
