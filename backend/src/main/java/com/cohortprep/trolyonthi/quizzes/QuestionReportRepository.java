package com.cohortprep.trolyonthi.quizzes;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface QuestionReportRepository extends JpaRepository<QuestionReport, Long> {
    boolean existsByQuestionIdAndRevisionAndReporterId(Long questionId, int revision, Long reporterId);
    long countByResolvedAtIsNull();

    List<QuestionReport> findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(List<Long> ids);

    @EntityGraph(attributePaths = "question")
    List<QuestionReport> findTop3ByResolvedAtIsNullOrderByIdDesc();

    @EntityGraph(attributePaths = {"question", "question.cohort"})
    Page<QuestionReport> findByResolvedAtIsNotNullOrderByResolvedAtDescIdDesc(Pageable pageable);
}
