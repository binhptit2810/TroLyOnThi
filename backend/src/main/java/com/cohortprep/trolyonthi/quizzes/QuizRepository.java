package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface QuizRepository extends JpaRepository<PersonalQuiz, Long> {
    List<PersonalQuiz> findAllByOwnerIdOrderByIdDesc(Long ownerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PersonalQuiz> findLockedByIdAndOwnerId(Long id, Long ownerId);

    Optional<PersonalQuiz> findByIdAndOwnerId(Long id, Long ownerId);
}
