-- Lưu nội dung bài giảng gắn với từng chương học phần (F03 / T07)
ALTER TABLE chapters
    ADD COLUMN lecture_content MEDIUMTEXT NULL;

ALTER TABLE chapters
    ADD COLUMN lecture_updated_at DATETIME(6) NULL;
