ALTER TABLE users ADD COLUMN policy_version VARCHAR(40);
ALTER TABLE users ADD COLUMN accepted_at DATETIME(6);
ALTER TABLE pending_registrations ADD COLUMN policy_version VARCHAR(40);
ALTER TABLE pending_registrations ADD COLUMN accepted_at DATETIME(6);
ALTER TABLE oauth_authorization_requests ADD COLUMN policy_version VARCHAR(40);
ALTER TABLE oauth_authorization_requests ADD COLUMN accepted_at DATETIME(6);

CREATE TABLE ai_consents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    provider VARCHAR(24) NOT NULL,
    notice_version VARCHAR(40) NOT NULL,
    granted_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    INDEX ix_privacy_grants(user_id,provider,id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE cohort_questions MODIFY COLUMN author_id BIGINT NULL;
ALTER TABLE community_quizzes MODIFY COLUMN owner_id BIGINT NULL;
ALTER TABLE community_quizzes MODIFY COLUMN source_quiz_id BIGINT NULL;
ALTER TABLE community_quizzes MODIFY COLUMN original_id BIGINT NULL;
ALTER TABLE question_reports MODIFY COLUMN reporter_id BIGINT NULL;
ALTER TABLE lecture_image_objects ADD COLUMN deletion_requested BOOLEAN NOT NULL DEFAULT FALSE;
