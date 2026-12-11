package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.Chapter;
import java.time.Instant;

public record ChapterResponse(
        Long id,
        Long courseId,
        String name,
        Integer position,
        Instant createdAt,
        Instant updatedAt
) {
    public static ChapterResponse from(Chapter chapter) {
        return new ChapterResponse(
                chapter.getId(),
                chapter.getCourse().getId(),
                chapter.getName(),
                chapter.getPosition(),
                chapter.getCreatedAt(),
                chapter.getUpdatedAt()
        );
    }
}
