CREATE TABLE study_days (
    owner_id BIGINT NOT NULL,
    study_date DATE NOT NULL,
    PRIMARY KEY (owner_id, study_date),
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Existing submission times are UTC. Only count attempts with a selected answer.
INSERT INTO study_days (owner_id, study_date)
SELECT DISTINCT q.owner_id, CAST(TIMESTAMPADD(HOUR, 7, a.submitted_at) AS DATE)
FROM quiz_attempts a JOIN personal_quizzes q ON q.id = a.quiz_id
WHERE EXISTS (SELECT 1 FROM quiz_attempt_answers x WHERE x.attempt_id = a.id AND x.selected_index >= 0);
