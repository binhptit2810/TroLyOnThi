-- Keep existing image IDs and paths. An image has one source of bytes.
ALTER TABLE lecture_images MODIFY COLUMN image_data MEDIUMBLOB NULL;
ALTER TABLE lecture_images ADD COLUMN object_key VARCHAR(128) NULL;
ALTER TABLE lecture_images ADD CONSTRAINT uq_lecture_image_object UNIQUE (object_key);
ALTER TABLE lecture_images ADD CONSTRAINT ck_lecture_image_source CHECK (
    (object_key IS NULL AND image_data IS NOT NULL)
    OR (object_key IS NOT NULL AND image_data IS NULL)
);

-- Retain an independent record across FK cascades and rolled-back uploads.
CREATE TABLE lecture_image_objects (
    object_key VARCHAR(128) PRIMARY KEY,
    storage_location VARCHAR(128) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_image_objects_location (storage_location, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
