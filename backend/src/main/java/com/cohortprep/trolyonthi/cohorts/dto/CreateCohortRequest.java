package com.cohortprep.trolyonthi.cohorts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCohortRequest(
        @NotBlank(message = "Tên lớp học phần không được để trống.")
        @Size(min = 2, max = 200, message = "Tên lớp học phần phải từ 2 đến 200 ký tự.")
        String name,

        @NotBlank(message = "Tên môn học liên kết không được để trống.")
        @Size(min = 2, max = 200, message = "Tên môn học phải từ 2 đến 200 ký tự.")
        String subjectName
) {
    public CreateCohortRequest {
        name = name != null ? name.trim() : null;
        subjectName = subjectName != null ? subjectName.trim() : null;
    }
}
