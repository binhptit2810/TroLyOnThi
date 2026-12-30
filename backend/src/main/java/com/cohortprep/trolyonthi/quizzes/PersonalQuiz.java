package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "personal_quizzes")
class PersonalQuiz {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "owner_id", nullable = false)
    private Long ownerId;
    @Column(name = "chapter_id")
    private Long chapterId;
    @Column(name = "course_id")
    private Long courseId;
    @Column(name = "original_id")
    private Long originalId;
    private boolean retired;
    @Column(length = 36)
    private String draftId;
    @Column(length = 64)
    private String draftAnswers;
    private Integer draftIndex;
    @Column(name = "bank_cohort_id")
    private Long bankCohortId;
    @Column(name = "bank_set_key", length = 320)
    private String bankSetKey;
    @Column(length = 180, nullable = false)
    private String title;
    @Column(name = "source_name", length = 200, nullable = false)
    private String sourceName;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "question_count")
    private int questionCount;
    @OneToMany(mappedBy = "quiz", cascade = CascadeType.PERSIST)
    @OrderBy("position ASC")
    private List<QuizQuestion> questions;

    protected PersonalQuiz() {}

    PersonalQuiz(Long ownerId, String sourceName, QuizDto.Save data) {
        this(ownerId, sourceName, data.title(), data.draft().questions());
        chapterId = data.chapterId();
        courseId = data.courseId();
    }

    static PersonalQuiz manual(Long user, QuizDto.Edit data, List<QuizDto.Question> questions) {
        var quiz = new PersonalQuiz(user, "Tự soạn", data.title(), questions);
        quiz.courseId = data.courseId();
        return quiz;
    }

    PersonalQuiz replace(String title, List<QuizDto.Question> questions) {
        var next = new PersonalQuiz(ownerId, sourceName, title, questions);
        next.originalId = originalId();
        next.courseId = courseId;
        next.chapterId = chapterId;
        retire();
        return next;
    }

    Long originalId() { return originalId == null ? id : originalId; }
    boolean retired() { return retired; }
    void retire() { retired = true; clearDraft(); }

    AttemptDto.Draft draft() {
        if (draftId == null) return null;
        return new AttemptDto.Draft(java.util.UUID.fromString(draftId), draftIndex,
                java.util.Arrays.stream(draftAnswers.split(",")).map(Integer::valueOf).toList());
    }

    void saveDraft(AttemptDto.Draft draft) {
        draftId = draft.submissionId().toString();
        draftIndex = draft.currentIndex();
        draftAnswers = String.join(",", draft.answers().stream().map(String::valueOf).toList());
    }

    void clearDraft() {
        draftId = null;
        draftIndex = null;
        draftAnswers = null;
    }

    static PersonalQuiz forCohort(Long owner, Long cohortId, String cohortName, BankDto.SetInfo set,
                                  List<QuizDto.Question> items) {
        var quiz = new PersonalQuiz(owner, cohortName, set.chapter() + " · Đề " + set.number(), items);
        quiz.bankCohortId = cohortId;
        quiz.bankSetKey = set.key();
        return quiz;
    }

    static PersonalQuiz forCommunity(Long owner, String title, String key, List<QuizDto.Question> items) {
        var quiz = new PersonalQuiz(owner, "Kho đề cộng đồng", title, items);
        quiz.bankSetKey = key;
        return quiz;
    }

    private PersonalQuiz(Long ownerId, String sourceName, String title, List<QuizDto.Question> items) {
        this.ownerId = ownerId;
        this.title = title.strip();
        this.sourceName = sourceName;
        this.createdAt = Instant.now();
        this.questionCount = items.size();
        this.questions = new java.util.ArrayList<>();
        for (var item : items) {
            questions.add(new QuizQuestion(this, questions.size(), item));
        }
    }

    QuizDto.Summary summary() {
        return new QuizDto.Summary(id, title, sourceName, createdAt, questionCount, bankCohortId,
                bankCohortId == null && bankSetKey != null, courseId);
    }

    String bankSetKey() {
        return bankSetKey;
    }

    QuizDto.Detail detail() {
        return new QuizDto.Detail(summary(), questions.stream().map(QuizQuestion::toDto).toList());
    }
}
