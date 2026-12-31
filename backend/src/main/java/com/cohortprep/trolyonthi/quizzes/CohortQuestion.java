package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.cohorts.Cohort;
import com.cohortprep.trolyonthi.users.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "cohort_questions")
class CohortQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "cohort_id")
    private Long cohortId;
    @Column(name = "community_id")
    private Long communityId;
    @Column(name = "author_id")
    private Long authorId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cohort_id", insertable = false, updatable = false)
    private Cohort cohort;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", insertable = false, updatable = false)
    private User author;
    @Column(name = "chapter_name", length = 180)
    private String chapter;
    @Column(length = 24)
    private String status;
    @Column(length = 16)
    private String origin;
    @Column(length = 600)
    private String prompt;
    @Column(name = "option_a", length = 400)
    private String optionA;
    @Column(name = "option_b", length = 400)
    private String optionB;
    @Column(name = "option_c", length = 400)
    private String optionC;
    @Column(name = "option_d", length = 400)
    private String optionD;
    @Column(name = "correct_index")
    private int correctIndex;
    @Column(length = 1200)
    private String explanation;
    @Column(name = "source_quote", length = 600)
    private String quote;
    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Column(length = 1000)
    private String feedback;
    private int revision;
    @Column(name = "reviewer_id")
    private Long reviewerId;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected CohortQuestion() {}

    static CohortQuestion shared(Long communityId, Long author, String title, QuizDto.Question question) {
        var item = new CohortQuestion();
        item.communityId = communityId;
        item.authorId = author;
        item.origin = "AI";
        item.chapter = title;
        item.status = "PENDING";
        item.submittedAt = Instant.now();
        item.updateContent(question);
        return item;
    }

    @PrePersist @PreUpdate
    private void checkScope() {
        if ((cohortId == null) == (communityId == null)) throw new IllegalStateException("Invalid question scope");
    }

    CohortQuestion(Long cohortId, Long authorId, String chapter, BankDto.Contribution data) {
        this.cohortId = cohortId;
        this.authorId = authorId;
        this.chapter = chapter;
        status = "PENDING";
        origin = data.lecture() == null ? "MANUAL" : "AI";
        updateContent(data.question());
        submittedAt = Instant.now();
    }

    private void updateContent(QuizDto.Question q) {
        prompt = QuizService.clean(q.prompt());
        optionA = q.options().get(0).strip();
        optionB = q.options().get(1).strip();
        optionC = q.options().get(2).strip();
        optionD = q.options().get(3).strip();
        correctIndex = q.correctIndex();
        explanation = q.explanation().strip();
        quote = q.quote().strip();
    }

    Long id() { return id; }
    int revision() { return revision; }
    String key() { return BankDto.key(id, revision); }
    String prompt() { return prompt; }
    String chapter() { return chapter; }
    Long communityId() { return communityId; }
    String cohortName() { return communityId == null ? cohort.getName() : "Cộng đồng"; }
    boolean inState(String expected) { return expected.equals(status); }
    boolean inCohort(Long id) { return id != null && id.equals(cohortId) && communityId == null; }
    boolean inCommunity() { return cohortId == null && communityId != null; }
    boolean byAuthor(Long user) { return user.equals(authorId); }
    boolean fromLecture() { return "AI".equals(origin); }

    void review(Long reviewer, String changes) {
        BankModerationService.requireRecipient(authorId, changes);
        feedback = changes;
        status = changes == null ? "PUBLISHED" : "NEEDS_REVISION";
        reviewedAt = Instant.now();
        reviewerId = reviewer;
    }

    void resubmit(String chapter, QuizDto.Question q) {
        this.chapter = chapter;
        updateContent(q);
        revision++;
        status = "PENDING";
        feedback = null;
        reviewedAt = null;
        reviewerId = null;
        submittedAt = Instant.now();
    }

    void correct(QuizDto.Question q) {
        updateContent(q);
        revision++;
    }

    void hide() { status = "HIDDEN"; }

    ModerationDto.Item moderation(List<ModerationDto.Issue> reports) {
        return new ModerationDto.Item(id, revision, cohortName(), inCommunity() ? "Đề cộng đồng" : cohort.getSubjectName(),
                chapter, author == null ? "Người dùng đã xóa" : author.getDisplayName(), authorId != null, origin, submittedAt, List.of(snapshot()), reports);
    }

    BankDto.Receipt receipt() {
        return new BankDto.Receipt(id, chapter, prompt, status, submittedAt, feedback, revision, origin,
                inState("NEEDS_REVISION") ? snapshot() : null);
    }

    QuizDto.Question snapshot() {
        return new QuizDto.Question(prompt, List.of(optionA, optionB, optionC, optionD), correctIndex, explanation, quote);
    }
}
