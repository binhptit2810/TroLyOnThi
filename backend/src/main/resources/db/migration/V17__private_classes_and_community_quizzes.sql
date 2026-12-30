CREATE TABLE community_quizzes (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    source_quiz_id BIGINT NOT NULL UNIQUE,
    owner_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    status VARCHAR(24) NOT NULL,
    revision INT NOT NULL DEFAULT 0,
    submitted_at DATETIME(6) NOT NULL,
    reviewer_id BIGINT NULL,
    reviewed_at DATETIME(6) NULL,
    feedback VARCHAR(1000) NULL,
    CHECK (status IN ('PENDING', 'PUBLISHED', 'NEEDS_REVISION', 'HIDDEN')),
    INDEX ix_community_status (status, id),
    INDEX ix_community_owner (owner_id, id),
    FOREIGN KEY (source_quiz_id) REFERENCES personal_quizzes(id) ON DELETE CASCADE,
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- V15/V16 questions keep their original cohort. Only an explicit share creates new rows.
ALTER TABLE cohort_questions MODIFY COLUMN cohort_id BIGINT NULL;
ALTER TABLE cohort_questions MODIFY COLUMN chapter_name VARCHAR(180) NOT NULL;
ALTER TABLE cohort_questions ADD COLUMN community_id BIGINT NULL;
ALTER TABLE cohort_questions ADD CONSTRAINT fk_question_community
    FOREIGN KEY (community_id) REFERENCES community_quizzes(id) ON DELETE CASCADE;
CREATE INDEX ix_community_questions ON cohort_questions(community_id, status, id);
