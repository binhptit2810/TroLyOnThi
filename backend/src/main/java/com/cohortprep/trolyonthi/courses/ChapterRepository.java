package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.courses.dto.StudyLesson;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    @Query("""
            select new com.cohortprep.trolyonthi.courses.dto.StudyLesson(s.name, c.name, c.lectureContent)
            from Chapter c join c.session s
            where c.course.owner.id = :owner and c.course.id = :course and s.course.id = :course
            order by s.id, c.position, c.id
            """)
    List<StudyLesson> studyLessons(@Param("owner") Long owner, @Param("course") Long course, Pageable page);

    List<Chapter> findAllByCourseIdOrderByPositionAscIdAsc(Long courseId);

    Optional<Chapter> findByIdAndCourseId(Long id, Long courseId);

    boolean existsByCourseIdAndPosition(Long courseId, Integer position);

    long countByCourseId(Long courseId);

    // Trashed lessons still reserve their position for restoration.
    @Query(value = "select coalesce(max(position), 0) from chapters where course_id = :courseId", nativeQuery = true)
    int findMaxPositionByCourseId(@Param("courseId") Long courseId);

    @Query("select c.course.id, count(c.id) from Chapter c where c.course.id in :courseIds group by c.course.id")
    List<Object[]> countGroupedByCourseIds(@Param("courseIds") Collection<Long> courseIds);
}
