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
    // A trashed lesson can be the last reference to another lesson's image.
    // Bypass the active-only Chapter filter here, never in study or AI queries.
    @Query(value = """
            delete from lecture_images
            where created_at < :cutoff
              and chapter_id in (select id from chapters where deleted_at is null and updated_at < :cutoff)
              and not exists (
                  select 1 from chapters ref
                  where ref.lecture_content is not null
                    and regexp_like(ref.lecture_content,
                        concat('/lecture/images/', lecture_images.id, '([^0-9]|$)'))
              )
            """, nativeQuery = true)
    int deleteUnusedBefore(@Param("cutoff") Instant cutoff);
}
