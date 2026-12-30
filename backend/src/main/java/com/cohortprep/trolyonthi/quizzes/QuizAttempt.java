package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quiz_attempts")
class QuizAttempt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    private PersonalQuiz quiz;
    @Column(name = "submission_id", length = 36, nullable = false)
    private String submissionId;
    @Column(name = "correct_count", nullable = false)
    private int correctCount;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;
    @ElementCollection
    @CollectionTable(name = "quiz_attempt_answers", joinColumns = @JoinColumn(name = "attempt_id"))
    @OrderColumn(name = "position_index")
    @Column(name = "selected_index", nullable = false)
    private List<Integer> answers;

    protected QuizAttempt() {}

    QuizAttempt(PersonalQuiz quiz, AttemptDto.Submit submission, int correctCount) {
        this.quiz = quiz;
        this.submissionId = submission.submissionId().toString();
        this.answers = new ArrayList<>(submission.answers());
        this.correctCount = correctCount;
        this.submittedAt = Instant.now();
    }

    String bankSetKey() { return quiz.bankSetKey(); }

    AttemptDto.Summary summary(boolean canRetry) {
        var info = quiz.summary();
        double score = Math.round(correctCount * 100.0 / info.count()) / 10.0;
        return new AttemptDto.Summary(id, info, submittedAt, correctCount, score, canRetry && !quiz.retired());
    }

    AttemptDto.Result result(List<AttemptDto.QuestionState> states) {
        return new AttemptDto.Result(summary(!states.contains(AttemptDto.QuestionState.WITHDRAWN)),
                List.copyOf(answers), quiz.detail().questions(), states);
    }
}
