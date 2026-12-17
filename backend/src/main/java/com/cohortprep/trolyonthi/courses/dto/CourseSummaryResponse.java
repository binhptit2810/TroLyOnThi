package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.Course;
import java.time.Instant;

public record CourseSummaryResponse(
        Long id,
        String name,
        long sessionCount,
        long chapterCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static CourseSummaryResponse from(Course course, long sessionCount, long chapterCount) {
        return new CourseSummaryResponse(
                course.getId(),
                course.getName(),
                sessionCount,
                chapterCount,
                course.getCreatedAt(),
                course.getUpdatedAt()
        );
    }
}
