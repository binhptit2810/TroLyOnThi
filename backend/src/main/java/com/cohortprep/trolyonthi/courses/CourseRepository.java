package com.cohortprep.trolyonthi.courses;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, Long> {
    boolean existsByIdAndOwnerId(Long id, Long ownerId);

    List<Course> findAllByOwnerIdOrderByCreatedAtDescIdDesc(Long ownerId);

    @Query("select c.owner.id, count(c.id) from Course c where c.owner.id in :ownerIds group by c.owner.id")
    List<Object[]> countGroupedByOwnerIds(@Param("ownerIds") Collection<Long> ownerIds);
}
