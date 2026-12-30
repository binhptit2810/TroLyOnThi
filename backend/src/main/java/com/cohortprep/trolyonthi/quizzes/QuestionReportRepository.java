package com.cohortprep.trolyonthi.quizzes;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface QuestionReportRepository extends JpaRepository<QuestionReport, Long> {
    boolean existsByQuestionIdAndRevisionAndReporterId(Long questionId, int revision, Long reporterId);
    @Query("select count(r) from QuestionReport r where r.question.cohortId is null and r.question.communityId is not null and r.question.status = 'PUBLISHED' and r.resolvedAt is null")
    long countCommunityOpen();

    List<QuestionReport> findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(List<Long> ids);

    @EntityGraph(attributePaths = "question")
    @Query("select r from QuestionReport r where r.question.cohortId is null and r.question.communityId is not null and r.question.status = 'PUBLISHED' and r.resolvedAt is null order by r.id desc")
    List<QuestionReport> recentCommunity(Pageable pageable);

    @EntityGraph(attributePaths = {"question", "question.cohort"})
    @Query("""
            select r from QuestionReport r join r.question q where r.resolvedAt is not null
            and ((q.cohortId = :cohortId and q.communityId is null)
                or (:cohortId is null and q.cohortId is null and q.communityId is not null))
            order by r.resolvedAt desc, r.id desc
            """)
    Page<QuestionReport> history(Long cohortId, Pageable pageable);
}
