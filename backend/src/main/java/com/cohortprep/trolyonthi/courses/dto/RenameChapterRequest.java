package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameChapterRequest(
        @NotBlank(message = "Vui lòng nhập tên chương mới.")
        @Size(min = 2, max = 200, message = "Tên chương phải từ 2 đến 200 ký tự.")
        String name
) {
    public RenameChapterRequest {
        name = name != null ? name.trim() : null;
    }
}
