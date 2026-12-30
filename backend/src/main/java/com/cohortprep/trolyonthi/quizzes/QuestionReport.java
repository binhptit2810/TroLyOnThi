package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "question_reports")
class QuestionReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private CohortQuestion question;
    @Column(name = "reporter_id")
    private Long reporterId;
    private int revision;
    @Column(length = 1000)
    private String reason;
    @Column(name = "created_at")
    private Instant createdAt;
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ModerationDto.Resolution resolution;
    @Column(name = "resolved_at")
    private Instant resolvedAt;
    @Column(name = "resolved_by")
    private Long resolvedBy;

    protected QuestionReport() {}

    QuestionReport(CohortQuestion question, Long reporterId, String reason) {
        this.question = question;
        this.reporterId = reporterId;
        this.revision = question.revision();
        this.reason = reason;
        createdAt = Instant.now();
    }

    void resolve(Long reviewer, ModerationDto.Resolution resolution) {
        this.resolution = resolution;
        resolvedAt = Instant.now();
        resolvedBy = reviewer;
    }

    Long questionId() { return question.id(); }

    ModerationDto.Issue issue() { return new ModerationDto.Issue(id, reason, createdAt); }

    ModerationDto.RecentReport recent() {
        return new ModerationDto.RecentReport(question.prompt(), reason, createdAt);
    }

    ModerationDto.Handled handled() {
        return new ModerationDto.Handled(id, question.cohortName(), question.chapter(), question.prompt(),
                reason, resolution, resolvedAt);
    }
}
