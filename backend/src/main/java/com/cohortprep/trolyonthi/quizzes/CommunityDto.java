package com.cohortprep.trolyonthi.quizzes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class CommunityDto {
    private CommunityDto() {}

    public record Share(@NotNull @Positive Long quizId, @NotNull @AssertTrue Boolean confirmed) {}
    public record Revision(@NotNull @Min(0) Integer revision, @NotBlank @Size(max = 180) String title,
                           @NotNull @Valid QuizDto.EditDraft draft) {}
    public record Published(Long id, String title, long count, Instant publishedAt) {}
    public record Catalogue(List<Published> items, long total, int pages) {}
    public record Submission(Long id, Long quizId, String title, String status, int revision, String feedback,
                             List<QuizDto.Question> editable) {}
}
