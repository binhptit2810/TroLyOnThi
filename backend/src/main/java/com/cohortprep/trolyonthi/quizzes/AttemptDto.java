package com.cohortprep.trolyonthi.quizzes;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AttemptDto {
    private AttemptDto() {}

    public record Prompt(String prompt, List<String> options) {}
    public enum QuestionState { AVAILABLE, REPORTED, WITHDRAWN }
    public record Practice(QuizDto.Summary quiz, UUID submissionId, List<Prompt> questions,
                           List<QuestionState> questionStates, Draft draft) {}
    public record Draft(@NotNull UUID submissionId, @NotNull @Min(0) Integer currentIndex,
                        @NotNull @Size(min = 1, max = 10) List<@NotNull @Min(-1) @Max(3) Integer> answers) {}
    public record Submit(@NotNull UUID submissionId,
                         @NotNull @Size(min = 1, max = 10) List<@NotNull @Min(-1) @Max(3) Integer> answers) {}
    public record Summary(Long id, QuizDto.Summary quiz, Instant submittedAt, int correctCount, double score,
                          boolean canRetry) {}
    public record Result(Summary attempt, List<Integer> answers, List<QuizDto.Question> questions,
                         List<QuestionState> questionStates) {}
}
