package com.cohortprep.trolyonthi.quizzes;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AttemptRepository extends JpaRepository<QuizAttempt, Long> {
    Optional<QuizAttempt> findByQuizAndSubmissionId(PersonalQuiz quiz, String submissionId);

    String ACCESSIBLE = """
            select a from QuizAttempt a join a.quiz q where q.ownerId = :ownerId
            and (q.bankCohortId is null or exists (
                select m.id from CohortMember m where m.cohort.id = q.bankCohortId and m.user.id = :ownerId))
            """;

    @EntityGraph(attributePaths = "quiz")
    @Query(ACCESSIBLE + " order by a.id desc")
    List<QuizAttempt> findAllByQuizOwnerIdOrderByIdDesc(Long ownerId);

    @Query(ACCESSIBLE + " and a.id = :id")
    Optional<QuizAttempt> findByIdAndQuizOwnerId(Long id, Long ownerId);
}
