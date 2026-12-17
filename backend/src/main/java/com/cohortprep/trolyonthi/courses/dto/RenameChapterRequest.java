package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RenameChapterRequest(
        @NotBlank(message = "Vui lòng nhập tên bài học mới.")
        @Size(min = 2, max = 200, message = "Tên bài học phải từ 2 đến 200 ký tự.")
        String name,

        @Positive(message = "Buổi học không hợp lệ.")
        Long sessionId
) {
    public RenameChapterRequest {
        name = name != null ? name.trim() : null;
    }
}
