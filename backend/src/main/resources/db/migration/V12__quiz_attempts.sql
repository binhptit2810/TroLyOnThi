CREATE TABLE quiz_attempts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    quiz_id BIGINT NOT NULL,
    submission_id VARCHAR(36) NOT NULL,
    correct_count INT NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    UNIQUE (quiz_id, submission_id),
    FOREIGN KEY (quiz_id) REFERENCES personal_quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_attempt_answers (
    attempt_id BIGINT NOT NULL,
    position_index INT NOT NULL,
    selected_index INT NOT NULL,
    PRIMARY KEY (attempt_id, position_index),
    CHECK (selected_index BETWEEN -1 AND 3),
    FOREIGN KEY (attempt_id) REFERENCES quiz_attempts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
