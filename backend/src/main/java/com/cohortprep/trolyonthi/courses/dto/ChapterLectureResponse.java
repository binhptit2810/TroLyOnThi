package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.Chapter;
import com.cohortprep.trolyonthi.courses.LectureHtmlSanitizer;
import java.time.Instant;

public record ChapterLectureResponse(
        Long id,
        Long courseId,
        Long sessionId,
        String sessionName,
        String courseName,
        String name,
        Integer position,
        String lectureContent,
        boolean hasLecture,
        int charCount,
        int wordCount,
        Instant lectureUpdatedAt,
        Instant updatedAt,
        long version,
        boolean autoSaved
) {
    public static ChapterLectureResponse from(Chapter chapter) {
        String content = java.util.Objects.requireNonNullElse(LectureHtmlSanitizer.sanitize(chapter.getLectureContent()), "");
        boolean hasLecture = LectureHtmlSanitizer.hasMeaningfulContent(content);
        String plain = LectureHtmlSanitizer.extractPlainText(content);
        int charCount = plain.length();
        int wordCount = plain.isBlank() ? 0 : plain.split("\\s+").length;
        return new ChapterLectureResponse(
                chapter.getId(),
                chapter.getCourse().getId(),
                chapter.getSession().getId(),
                chapter.getSession().getName(),
                chapter.getCourse().getName(),
                chapter.getName(),
                chapter.getPosition(),
                content,
                hasLecture,
                charCount,
                wordCount,
                chapter.getLectureUpdatedAt(),
                chapter.getUpdatedAt(),
                chapter.getVersion(),
                chapter.isAutoSaved()
        );
    }
}
