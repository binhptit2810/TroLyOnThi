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

interface CohortQuestionRepository extends JpaRepository<CohortQuestion, Long> {
    interface Published {
        Long getId();
        String getChapter();
        int getRevision();
    }

    @Query("""
            select q.id as id, q.chapter as chapter, q.revision as revision from CohortQuestion q
            where q.cohortId = :cohortId and q.status = 'PUBLISHED'
            order by q.id
            """)
    List<Published> published(Long cohortId);

    // Open and submit must see the latest moderation decision until the transaction commits.
    @Lock(LockModeType.PESSIMISTIC_READ)
    List<CohortQuestion> findByCohortIdAndStatusAndIdInOrderById(Long cohortId, String status, List<Long> ids);

    interface Visibility {
        Long getId();
        int getRevision();
        Long getReportId();
    }

    @Query("""
            select q.id as id, q.revision as revision, r.id as reportId from CohortQuestion q
            left join QuestionReport r on r.question = q and r.reporterId = :user and r.revision = q.revision
            where q.id in :ids and q.status = 'PUBLISHED'
            """)
    List<Visibility> visibility(Long user, List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CohortQuestion> findLockedById(Long id);

    List<CohortQuestion> findByCommunityIdInAndCohortIdIsNullOrderById(List<Long> ids);
    List<CohortQuestion> findByCommunityIdAndCohortIdIsNullAndStatusOrderById(Long id, String status);
    long countByCommunityIdAndStatus(Long id, String status);

    @EntityGraph(attributePaths = {"cohort", "author"})
    @Query("""
            select q from CohortQuestion q join q.cohort c where q.cohortId = :cohortId
            and q.communityId is null and q.status = :status
            and (locate(lower(:search), lower(c.name)) > 0 or locate(lower(:search), lower(q.chapter)) > 0
            or locate(lower(:search), lower(c.subjectName)) > 0 or locate(lower(:search), lower(q.prompt)) > 0)
            order by q.submittedAt, q.id
            """)
    Page<CohortQuestion> reviewQueue(Long cohortId, String status, String search, Pageable pageable);

    @EntityGraph(attributePaths = {"cohort", "author"})
    @Query("""
            select q from CohortQuestion q where
            ((q.cohortId = :cohortId and q.communityId is null)
                or (:cohortId is null and q.cohortId is null and q.communityId is not null))
            and q.status = 'PUBLISHED' and exists (
                select r.id from QuestionReport r where r.question = q and r.resolvedAt is null)
            order by q.id desc
            """)
    Page<CohortQuestion> reported(Long cohortId, Pageable pageable);

    @Query("""
            select q from CohortQuestion q where q.cohortId = :cohortId and q.authorId = :authorId
            order by q.id desc
            """)
    List<CohortQuestion> mine(Long cohortId, Long authorId);

    boolean existsByCohortIdAndAuthorIdAndChapterIgnoreCaseAndPromptIgnoreCaseAndStatusIn(
            Long cohortId, Long authorId, String chapter, String prompt, List<String> statuses);
}
