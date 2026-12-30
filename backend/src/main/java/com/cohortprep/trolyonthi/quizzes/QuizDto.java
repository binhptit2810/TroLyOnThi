package com.cohortprep.trolyonthi.quizzes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class QuizDto {
    private QuizDto() {}

    public record Model(String id, String label, boolean available, int maxChars) {}
    public record Generate(@NotNull Long courseId, @NotNull Long chapterId,
                           @NotBlank String model, @NotNull Integer count,
                           @NotBlank @Size(max = 24000) String source) {}
    public record Question(@NotBlank @Size(max = 600) String prompt,
                           @NotNull @Size(min = 4, max = 4) List<@NotBlank @Size(max = 400) String> options,
                           @NotNull @Min(0) @Max(3) Integer correctIndex,
                           @NotBlank @Size(max = 1200) String explanation,
                           @NotBlank @Size(min = 10, max = 600) String quote) {}
    public record Draft(@NotNull @Size(min = 1, max = 10) List<@Valid @NotNull Question> questions) {}
    public record Save(@NotNull Long courseId, @NotNull Long chapterId,
                       @NotBlank @Size(max = 180) String title, @Valid @NotNull Draft draft) {}
    public record Summary(Long id, String title, String sourceName, Instant createdAt, int count,
                          Long bankCohortId, boolean community) {}
    public record Detail(Summary quiz, List<Question> questions) {}
}
