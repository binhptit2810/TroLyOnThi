package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "quiz_questions")
class QuizQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    private PersonalQuiz quiz;
    @Column(name = "position_index")
    private int position;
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

    protected QuizQuestion() {}

    QuizQuestion(PersonalQuiz quiz, int position, QuizDto.Question data) {
        this.quiz = quiz;
        this.position = position;
        prompt = data.prompt().strip();
        optionA = data.options().get(0).strip();
        optionB = data.options().get(1).strip();
        optionC = data.options().get(2).strip();
        optionD = data.options().get(3).strip();
        correctIndex = data.correctIndex();
        explanation = data.explanation().strip();
        quote = data.quote().strip();
    }

    QuizDto.Question toDto() {
        return new QuizDto.Question(prompt, List.of(optionA, optionB, optionC, optionD),
                correctIndex, explanation, quote);
    }
}
