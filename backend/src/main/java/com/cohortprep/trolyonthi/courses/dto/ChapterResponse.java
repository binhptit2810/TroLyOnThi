package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.Chapter;
import java.time.Instant;

public record ChapterResponse(
        Long id,
        Long courseId,
        Long sessionId,
        String name,
        Integer position,
        boolean hasLecture,
        int lectureCharCount,
        Instant lectureUpdatedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static ChapterResponse from(Chapter chapter) {
        return new ChapterResponse(
                chapter.getId(),
                chapter.getCourse().getId(),
                chapter.getSession().getId(),
                chapter.getName(),
                chapter.getPosition(),
                chapter.hasLectureContent(),
                chapter.getLectureCharCount(),
                chapter.getLectureUpdatedAt(),
                chapter.getCreatedAt(),
                chapter.getUpdatedAt()
        );
    }
}
