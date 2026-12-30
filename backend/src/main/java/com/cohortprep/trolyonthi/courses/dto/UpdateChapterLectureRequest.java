package com.cohortprep.trolyonthi.courses.dto;

import jakarta.validation.constraints.Size;

public record UpdateChapterLectureRequest(
        @Size(max = 500_000, message = "Nội dung bài giảng tối đa 500.000 ký tự.")
        String lectureContent,
        @jakarta.validation.constraints.NotNull Long version,
        boolean autoSave
) {
}
