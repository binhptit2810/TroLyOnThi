package com.cohortprep.trolyonthi.quizzes;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CommunityQuizRepository extends JpaRepository<CommunityQuiz, Long> {
    boolean existsBySourceQuizId(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CommunityQuiz> findByOriginalIdAndStatusInOrderById(Long originalId, List<String> states);
    long countByStatus(String status);
    List<CommunityQuiz> findByOwnerIdOrderByIdDesc(Long user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CommunityQuiz> findLockedById(Long id);

    @EntityGraph(attributePaths = "owner")
    Page<CommunityQuiz> findByStatusAndTitleContainingIgnoreCaseOrderBySubmittedAtAscIdAsc(
            String status, String search, Pageable pageable);

    @Query("""
            select new com.cohortprep.trolyonthi.quizzes.CommunityDto$Published(
                c.id, c.title, (select count(q) from CohortQuestion q where q.communityId = c.id
                and q.cohortId is null and q.status = 'PUBLISHED'), c.reviewedAt)
            from CommunityQuiz c where c.status = 'PUBLISHED' and locate(lower(:search), lower(c.title)) > 0
            order by c.reviewedAt desc, c.id desc
            """)
    Page<CommunityDto.Published> published(String search, Pageable pageable);
}
