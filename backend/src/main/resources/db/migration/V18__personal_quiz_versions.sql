-- Existing attempts keep their original quiz_id and ordered question snapshots.
ALTER TABLE personal_quizzes ADD COLUMN retired BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE personal_quizzes ADD COLUMN original_id BIGINT NULL;
ALTER TABLE personal_quizzes ADD COLUMN course_id BIGINT NULL;
UPDATE personal_quizzes SET course_id = (SELECT c.course_id FROM chapters c WHERE c.id = personal_quizzes.chapter_id)
WHERE chapter_id IS NOT NULL;
ALTER TABLE personal_quizzes ADD CONSTRAINT fk_quiz_course FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE SET NULL;
CREATE INDEX ix_library ON personal_quizzes(owner_id, retired, course_id, id);

ALTER TABLE community_quizzes ADD COLUMN original_id BIGINT NULL;
UPDATE community_quizzes SET original_id = source_quiz_id;
ALTER TABLE community_quizzes MODIFY COLUMN original_id BIGINT NOT NULL;
CREATE INDEX ix_shared_versions ON community_quizzes(original_id, status);
