package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionRequest(
        @NotBlank(message = "Vui lòng nhập tên buổi học.")
        @Size(min = 2, max = 200, message = "Tên buổi học phải từ 2 đến 200 ký tự.")
        String name
) {
    public SessionRequest {
        name = name == null ? null : name.trim();
    }
}
