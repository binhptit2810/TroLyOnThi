package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.Course;
import java.time.Instant;
import java.util.List;

public record CourseDetailResponse(
        Long id,
        String name,
        List<ChapterResponse> chapters,
        Instant createdAt,
        Instant updatedAt
) {
    public static CourseDetailResponse from(Course course, List<ChapterResponse> chapters) {
        return new CourseDetailResponse(
                course.getId(),
                course.getName(),
                chapters,
                course.getCreatedAt(),
                course.getUpdatedAt()
        );
    }
}
