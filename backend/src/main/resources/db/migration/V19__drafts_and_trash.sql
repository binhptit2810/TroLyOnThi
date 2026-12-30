ALTER TABLE personal_quizzes ADD COLUMN draft_id VARCHAR(36);
ALTER TABLE personal_quizzes ADD COLUMN draft_answers VARCHAR(64);
ALTER TABLE personal_quizzes ADD COLUMN draft_index INT;
ALTER TABLE chapters ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE chapters ADD COLUMN auto_saved BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE courses ADD COLUMN deleted_at DATETIME(6);
ALTER TABLE courses ADD COLUMN trash_root VARCHAR(12);
CREATE INDEX ix_courses_trash ON courses(deleted_at);

ALTER TABLE course_sessions ADD COLUMN deleted_at DATETIME(6);
ALTER TABLE course_sessions ADD COLUMN trash_root VARCHAR(12);
CREATE INDEX ix_course_sessions_trash ON course_sessions(deleted_at);

ALTER TABLE chapters ADD COLUMN deleted_at DATETIME(6);
ALTER TABLE chapters ADD COLUMN trash_root VARCHAR(12);
CREATE INDEX ix_chapters_trash ON chapters(deleted_at);
