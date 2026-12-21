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
        this.ownerId = ownerId;
        this.chapterId = data.chapterId();
        this.title = data.title().strip();
        this.sourceName = sourceName;
        this.createdAt = Instant.now();
        this.questionCount = data.draft().questions().size();
        this.questions = new java.util.ArrayList<>();
        for (var item : data.draft().questions()) {
            questions.add(new QuizQuestion(this, questions.size(), item));
        }
    }

    QuizDto.Summary summary() {
        return new QuizDto.Summary(id, title, sourceName, createdAt, questionCount);
    }

    QuizDto.Detail detail() {
        return new QuizDto.Detail(summary(), questions.stream().map(QuizQuestion::toDto).toList());
    }
}
