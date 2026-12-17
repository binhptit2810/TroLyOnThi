-- Lưu ảnh đính kèm / ảnh dán từ trang web khác trong bài giảng của từng chương
CREATE TABLE lecture_images (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chapter_id BIGINT NOT NULL,
    content_type VARCHAR(64) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    size_bytes INT NOT NULL,
    image_data MEDIUMBLOB NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_lecture_images PRIMARY KEY (id),
    CONSTRAINT fk_lecture_images_chapter FOREIGN KEY (chapter_id) REFERENCES chapters (id) ON DELETE CASCADE,
    INDEX idx_lecture_images_chapter_id (chapter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
