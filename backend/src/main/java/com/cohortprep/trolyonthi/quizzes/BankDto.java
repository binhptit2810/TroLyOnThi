package com.cohortprep.trolyonthi.quizzes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public final class BankDto {
    private BankDto() {}

    // Only decode keys derived from the server catalogue or an existing quiz.
    static List<Long> questionIds(String key) {
        return Arrays.stream(key.split("-")).map(part -> Long.valueOf(part.split("[.]")[0])).toList();
    }

    static String key(Long id, int revision) {
        return revision == 0 ? id.toString() : id + "." + revision;
    }

    static boolean matches(List<CohortQuestion> questions, String key) {
        return String.join("-", questions.stream().map(CohortQuestion::key).toList()).equals(key);
    }

    public record Lecture(@Positive @NotNull Long courseId, @Positive @NotNull Long chapterId) {}

    public record Contribution(@NotBlank @Size(max = 120) String chapter,
                               @Valid @NotNull QuizDto.Question question,
                               @Valid Lecture lecture) {}

    public record Receipt(Long id, String chapter, String prompt, String status, Instant submittedAt,
                          String feedback, int revision, String origin, QuizDto.Question editable) {}
    public record Revision(@NotNull @Min(0) Integer revision, @NotBlank @Size(max = 120) String chapter,
                           @Valid @NotNull QuizDto.Question question) {}
    public record Report(@NotBlank @Size(max = 1000) String reason) {}
    public record SetInfo(String key, String chapter, int number, int count) {}
    public record Bank(List<String> chapters, List<SetInfo> sets) {}
}
