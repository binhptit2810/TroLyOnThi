package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCourseRequest(
        @NotBlank(message = "Vui lòng nhập tên môn học.")
        @Size(min = 2, max = 200, message = "Tên môn học phải từ 2 đến 200 ký tự.")
        String name
) {
    public CreateCourseRequest {
        name = name != null ? name.trim() : null;
    }
}
