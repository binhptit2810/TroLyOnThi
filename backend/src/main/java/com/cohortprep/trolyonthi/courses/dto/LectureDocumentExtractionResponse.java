package com.cohortprep.trolyonthi.courses.dto;

public record LectureDocumentExtractionResponse(
        String fileName,
        String fileType,
        long sizeBytes,
        Integer pageCount,
        String extractedText,
        String extractedHtml,
        int charCount,
        int wordCount,
        boolean possiblyScanned,
        String warning
) {
}
