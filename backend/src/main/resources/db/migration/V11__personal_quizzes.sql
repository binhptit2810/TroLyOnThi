CREATE TABLE personal_quizzes (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    chapter_id BIGINT NULL,
    title VARCHAR(180) NOT NULL,
    source_name VARCHAR(200) NOT NULL,
    question_count INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX ix_quizzes_owner (owner_id, id),
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE quiz_questions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    quiz_id BIGINT NOT NULL,
    position_index INT NOT NULL,
    prompt VARCHAR(600) NOT NULL,
    option_a VARCHAR(400) NOT NULL,
    option_b VARCHAR(400) NOT NULL,
    option_c VARCHAR(400) NOT NULL,
    option_d VARCHAR(400) NOT NULL,
    correct_index INT NOT NULL,
    explanation VARCHAR(1200) NOT NULL,
    source_quote VARCHAR(600) NOT NULL,
    UNIQUE (quiz_id, position_index),
    FOREIGN KEY (quiz_id) REFERENCES personal_quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
