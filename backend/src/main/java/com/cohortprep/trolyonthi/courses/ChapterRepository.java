package com.cohortprep.trolyonthi.courses;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    List<Chapter> findAllByCourseIdOrderByPositionAscIdAsc(Long courseId);

    Optional<Chapter> findByIdAndCourseId(Long id, Long courseId);

    boolean existsByCourseIdAndPosition(Long courseId, Integer position);

    long countByCourseId(Long courseId);

    @Query("select coalesce(max(c.position), 0) from Chapter c where c.course.id = :courseId")
    int findMaxPositionByCourseId(@Param("courseId") Long courseId);

    @Query("select c.course.id, count(c.id) from Chapter c where c.course.id in :courseIds group by c.course.id")
    List<Object[]> countGroupedByCourseIds(@Param("courseIds") Collection<Long> courseIds);

    void deleteAllByCourseId(Long courseId);
}
