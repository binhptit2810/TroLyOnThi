package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.LectureImage;

public record LectureImageResponse(
        Long id,
        String url,
        String contentType,
        int sizeBytes
) {
    public static LectureImageResponse from(Long courseId, Long chapterId, LectureImage image) {
        String url = "/api/v1/courses/" + courseId + "/chapters/" + chapterId + "/lecture/images/" + image.getId();
        return new LectureImageResponse(
                image.getId(),
                url,
                image.getContentType(),
                image.getSizeBytes()
        );
    }
}
