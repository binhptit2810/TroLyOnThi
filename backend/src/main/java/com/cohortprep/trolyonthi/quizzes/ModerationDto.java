package com.cohortprep.trolyonthi.quizzes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class ModerationDto {
    private ModerationDto() {}

    public enum Decision { PUBLISH, REQUEST_CHANGES }
    public enum Resolution { KEEP, EDIT, HIDE }
    public record Review(@NotNull Decision decision, @NotNull @Min(0) Integer revision,
                         @Size(max = 1000) String feedback) {}
    public record Resolve(@NotNull Resolution resolution, @NotNull @Min(0) Integer revision,
                          @NotNull @Positive Long latestReportId, @Valid QuizDto.EditQuestion question) {}
    public record Issue(Long id, String reason, Instant createdAt) {}
    public record Item(Long id, int revision, String cohort, String subject, String chapter,
                       String author, boolean canReceiveFeedback, String origin, Instant submittedAt, List<QuizDto.Question> questions,
                       List<Issue> reports) {}
    public record Queue(List<Item> items, long total, int pages) {}
    public record Handled(Long id, String cohort, String chapter, String prompt, String reason,
                          Resolution resolution, Instant resolvedAt) {}
    public record History(List<Handled> items, long total, int pages) {}
    public record RecentReport(String prompt, String reason, Instant createdAt) {}
    public record Stats(long pending, long reports, List<RecentReport> recent) {}
}
