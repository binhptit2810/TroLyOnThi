package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.courses.dto.CourseOutlineRow;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseSessionRepository extends JpaRepository<CourseSession, Long> {
    // Read titles without loading the lecture text of an entire course.
    @Query("""
            select new com.cohortprep.trolyonthi.courses.dto.CourseOutlineRow(s.name, c.id, c.name)
            from CourseSession s left join Chapter c on c.session.id = s.id and c.course.id = s.course.id
            where s.course.owner.id = :owner and s.course.id = :course
            order by s.id, c.position, c.id
            """)
    List<CourseOutlineRow> outline(@Param("owner") Long owner, @Param("course") Long course);

    @Query("select s.course.id, count(s.id) from CourseSession s where s.course.id in :ids group by s.course.id")
    List<Object[]> countsByCourse(@Param("ids") List<Long> ids);

    long countByCourseId(Long courseId);
    List<CourseSession> findAllByCourseIdOrderByIdAsc(Long courseId);
    Optional<CourseSession> findByIdAndCourseId(Long id, Long courseId);
    Optional<CourseSession> findFirstByCourseIdOrderByIdAsc(Long courseId);
}
