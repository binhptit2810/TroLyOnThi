CREATE TABLE cohort_questions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cohort_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    chapter_name VARCHAR(120) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    origin VARCHAR(16) NOT NULL,
    prompt VARCHAR(600) NOT NULL,
    option_a VARCHAR(400) NOT NULL,
    option_b VARCHAR(400) NOT NULL,
    option_c VARCHAR(400) NOT NULL,
    option_d VARCHAR(400) NOT NULL,
    correct_index INT NOT NULL,
    explanation VARCHAR(1200) NOT NULL,
    source_quote VARCHAR(600) NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    CHECK (correct_index BETWEEN 0 AND 3),
    CHECK (status IN ('PENDING', 'PUBLISHED', 'NEEDS_REVISION', 'HIDDEN')),
    CHECK (origin IN ('MANUAL', 'AI')),
    INDEX ix_bank_chapter (cohort_id, status, chapter_name, id),
    INDEX ix_bank_author (cohort_id, author_id, id),
    FOREIGN KEY (cohort_id) REFERENCES cohorts(id) ON DELETE CASCADE,
    FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- One immutable practice copy per learner and published set, separate from their personal library.
ALTER TABLE personal_quizzes ADD COLUMN bank_cohort_id BIGINT NULL;
ALTER TABLE personal_quizzes ADD COLUMN bank_set_key VARCHAR(240) NULL;
ALTER TABLE personal_quizzes ADD CONSTRAINT fk_quiz_bank_cohort
    FOREIGN KEY (bank_cohort_id) REFERENCES cohorts(id) ON DELETE CASCADE;
CREATE UNIQUE INDEX uq_learner_bank_set ON personal_quizzes(owner_id, bank_cohort_id, bank_set_key);
