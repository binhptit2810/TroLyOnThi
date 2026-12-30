ALTER TABLE cohort_questions ADD COLUMN feedback VARCHAR(1000) NULL;
ALTER TABLE cohort_questions ADD COLUMN revision INT NOT NULL DEFAULT 0;
ALTER TABLE cohort_questions ADD COLUMN reviewed_at DATETIME(6) NULL;
ALTER TABLE cohort_questions ADD COLUMN reviewer_id BIGINT NULL;
ALTER TABLE cohort_questions ADD CONSTRAINT fk_bank_reviewer
    FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE SET NULL;
CREATE INDEX ix_question_review ON cohort_questions(status, submitted_at, id);

-- Up to 10 pairs of BIGINT id and INT revision. Existing keys represent revision zero.
ALTER TABLE personal_quizzes MODIFY COLUMN bank_set_key VARCHAR(320) NULL;

CREATE TABLE question_reports (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    revision INT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    resolution VARCHAR(16) NULL,
    resolved_at DATETIME(6) NULL,
    resolved_by BIGINT NULL,
    CHECK (resolution IN ('EDIT', 'HIDE', 'KEEP')),
    UNIQUE (question_id, revision, reporter_id),
    INDEX ix_report_queue (resolved_at, id),
    FOREIGN KEY (question_id) REFERENCES cohort_questions(id) ON DELETE CASCADE,
    FOREIGN KEY (reporter_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (resolved_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
