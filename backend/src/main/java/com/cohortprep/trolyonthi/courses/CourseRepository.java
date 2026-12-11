package com.cohortprep.trolyonthi.courses;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findAllByOwnerIdOrderByCreatedAtDescIdDesc(Long ownerId);
}
