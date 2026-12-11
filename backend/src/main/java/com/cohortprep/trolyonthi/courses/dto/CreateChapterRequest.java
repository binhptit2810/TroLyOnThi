package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateChapterRequest(
        @NotBlank(message = "Vui lòng nhập tên chương.")
        @Size(min = 2, max = 200, message = "Tên chương phải từ 2 đến 200 ký tự.")
        String name,

        @Min(value = 1, message = "Vị trí chương phải lớn hơn hoặc bằng 1.")
        Integer position
) {
    public CreateChapterRequest {
        name = name != null ? name.trim() : null;
    }
}
