package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface QuizRepository extends JpaRepository<PersonalQuiz, Long> {
    String PERSONAL = "select q from PersonalQuiz q where q.ownerId = :ownerId and q.retired = false and q.bankCohortId is null and q.bankSetKey is null";
    @Query(PERSONAL + " order by q.id desc")
    List<PersonalQuiz> personalLibrary(Long ownerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(PERSONAL + " and q.id = :id")
    Optional<PersonalQuiz> lockPersonal(Long id, Long ownerId);
    @Query(PERSONAL + " and q.id = :id")
    Optional<PersonalQuiz> personalSource(Long id, Long ownerId);
    Optional<PersonalQuiz> findByOwnerIdAndBankCohortIdAndBankSetKey(Long ownerId, Long cohortId, String key);

    String ACCESSIBLE = """
            select q from PersonalQuiz q where q.id = :id and q.ownerId = :ownerId and q.retired = false
            and (q.bankCohortId is null or exists (
                select m.id from CohortMember m where m.cohort.id = q.bankCohortId and m.user.id = :ownerId))
            """;

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(ACCESSIBLE)
    Optional<PersonalQuiz> findLockedByIdAndOwnerId(Long id, Long ownerId);

    @Query(ACCESSIBLE)
    Optional<PersonalQuiz> findByIdAndOwnerId(Long id, Long ownerId);
}
