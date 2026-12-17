package com.cohortprep.trolyonthi.courses;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LectureImageRepository extends JpaRepository<LectureImage, Long> {

    Optional<LectureImage> findByIdAndChapterId(Long id, Long chapterId);
}
