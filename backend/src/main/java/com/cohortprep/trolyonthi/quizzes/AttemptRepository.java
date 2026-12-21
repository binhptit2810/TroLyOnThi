package com.cohortprep.trolyonthi.quizzes;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface AttemptRepository extends JpaRepository<QuizAttempt, Long> {
    Optional<QuizAttempt> findByQuizAndSubmissionId(PersonalQuiz quiz, String submissionId);

    @EntityGraph(attributePaths = "quiz")
    List<QuizAttempt> findAllByQuizOwnerIdOrderByIdDesc(Long ownerId);

    Optional<QuizAttempt> findByIdAndQuizOwnerId(Long id, Long ownerId);
}
