package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateChapterRequest(
        @NotBlank(message = "Vui lòng nhập tên bài học.")
        @Size(min = 2, max = 200, message = "Tên bài học phải từ 2 đến 200 ký tự.")
        String name,

        @Min(value = 1, message = "Vị trí bài học phải lớn hơn hoặc bằng 1.")
        Integer position,

        @Positive(message = "Buổi học không hợp lệ.")
        Long sessionId
) {
    public CreateChapterRequest {
        name = name != null ? name.trim() : null;
    }
}
