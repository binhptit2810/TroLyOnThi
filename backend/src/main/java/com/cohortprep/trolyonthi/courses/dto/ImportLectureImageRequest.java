package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ImportLectureImageRequest(
        @NotBlank(message = "Đường dẫn ảnh không được để trống.")
        @Size(max = 2000, message = "Đường dẫn ảnh quá dài.")
        String url
) {
}
