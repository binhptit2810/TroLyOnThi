package com.cohortprep.trolyonthi.courses;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LectureImageRepository extends JpaRepository<LectureImage, Long> {

    Optional<LectureImage> findByIdAndChapterId(Long id, Long chapterId);

    // Kiểm tra cả chương khác vì người học có thể sao chép ảnh giữa các bài.
    // Chỉ so khớp theo đường dẫn, không tải MEDIUMBLOB vào JVM.
    @Transactional
    @Modifying
    @Query("""
            delete from LectureImage i
            where i.createdAt < :cutoff
              and i.chapter.id in (select c.id from Chapter c where c.updatedAt < :cutoff)
              and not exists (
                  select ref.id from Chapter ref
                  where ref.lectureContent is not null
                    and function('regexp_like', ref.lectureContent,
                        concat('/lecture/images/', cast(i.id as string), '([^0-9]|$)')) = true
              )
            """)
    int deleteUnusedBefore(@Param("cutoff") Instant cutoff);
}
