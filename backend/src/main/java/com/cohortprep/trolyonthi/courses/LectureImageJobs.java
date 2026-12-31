package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ImageStorageException;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class LectureImageJobs {
    private static final Logger log = LoggerFactory.getLogger(LectureImageJobs.class);
    private final CloudinaryImageClient cloudinary;
    private final JdbcTemplate db;
    private final LectureImageRepository images;
    private final LectureImageStorage storage;
    private final boolean migrate;

    LectureImageJobs(CloudinaryImageClient cloudinary, JdbcTemplate db, LectureImageRepository images,
                     LectureImageStorage storage, @Value("${app.cloudinary.migrate-existing}") boolean migrate) {
        this.cloudinary = cloudinary;
        this.db = db;
        this.images = images;
        this.storage = storage;
        this.migrate = migrate;
    }

    @Scheduled(initialDelay = 60000, fixedDelay = 300000)
    public void migrateBatch() {
        if (!cloudinary.enabled() || !migrate) return;
        var ids = db.queryForList("select id from lecture_images where object_key is null order by id limit 20",
                Long.class);
        for (Long id : ids) {
            LectureImage image = images.findById(id).orElse(null);
            if (image == null || image.getObjectKey() != null) continue;
            try {
                storage.externalize(image);
                db.update("update lecture_images set object_key = ?, image_data = null where id = ? and object_key is null",
                        image.getObjectKey(), id);
            } catch (ImageStorageException ex) {
                log.warn("Tạm dừng chuyển ảnh {} lên Cloudinary. Bản gốc được giữ lại.", id);
                return;
            }
        }
    }

    // Handles abandoned uploads, rolled-back writes and cascaded chapter/course deletes.
    @Scheduled(initialDelay = 120000, fixedDelay = 3600000)
    public void removeUnlinkedObjects() {
        if (!cloudinary.enabled()) return;
        var keys = db.queryForList("""
                select o.object_key from lecture_image_objects o
                where o.storage_location = ? and (o.deletion_requested = true or o.created_at < ?)
                  and not exists (select 1 from lecture_images i where i.object_key = o.object_key)
                order by o.deletion_requested desc, o.created_at limit 100
                """, String.class, cloudinary.location(), Instant.now().minus(Duration.ofDays(1)));
        for (String key : keys) {
            try {
                cloudinary.delete(key);
                db.update("delete from lecture_image_objects where object_key = ? and storage_location = ?",
                        key, cloudinary.location());
            } catch (ImageStorageException ex) {
                log.warn("Chưa thể dọn kho ảnh Cloudinary. Sẽ thử lại ở lần chạy kế tiếp.");
                return;
            }
        }
    }
}
