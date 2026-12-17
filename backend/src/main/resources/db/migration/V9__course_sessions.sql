-- Chapters remain the lesson records so lecture and image URLs stay valid.
CREATE TABLE course_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    CONSTRAINT pk_course_sessions PRIMARY KEY (id),
    CONSTRAINT uq_session_course UNIQUE (course_id, id),
    CONSTRAINT fk_session_course FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO course_sessions (course_id, name)
SELECT DISTINCT course_id, 'Bài học đã có' FROM chapters;

ALTER TABLE chapters ADD COLUMN session_id BIGINT NULL;
UPDATE chapters SET session_id = (
    SELECT s.id FROM course_sessions s WHERE s.course_id = chapters.course_id
), updated_at = updated_at;
ALTER TABLE chapters MODIFY COLUMN session_id BIGINT NOT NULL;
ALTER TABLE chapters ADD CONSTRAINT fk_chapter_session
    FOREIGN KEY (course_id, session_id) REFERENCES course_sessions (course_id, id) ON DELETE CASCADE;
