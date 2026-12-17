package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ImageStorageException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class LectureImageStorage {
    private final CloudinaryImageClient cloudinary;
    private final JdbcTemplate db;

    LectureImageStorage(CloudinaryImageClient cloudinary, JdbcTemplate db) {
        this.cloudinary = cloudinary;
        this.db = db;
    }

    // Suspend the caller's transaction. The registry must survive a later database rollback.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void externalize(LectureImage image) {
        if (!cloudinary.enabled() || image.getObjectKey() != null) return;
        String key = "lectures/" + UUID.randomUUID();
        db.update("insert into lecture_image_objects(object_key, storage_location, created_at) values (?, ?, ?)",
                key, cloudinary.location(), Instant.now());
        byte[] data = image.getImageData();
        cloudinary.put(key, data, image.getContentType());
        // Verify the exact bytes before dropping the local copy.
        if (!MessageDigest.isEqual(data, cloudinary.get(key))) throw new ImageStorageException();
        image.moveToObject(key);
    }

    byte[] read(LectureImage image) {
        if (image.getObjectKey() == null) return image.getImageData();
        byte[] data = cloudinary.get(image.getObjectKey());
        if (data.length != image.getSizeBytes()) throw new ImageStorageException();
        return data;
    }
}
