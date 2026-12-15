ALTER TABLE users
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE users
    ADD COLUMN email_verified_at DATETIME(6) NULL;

-- Giữ quyền đăng nhập cho các tài khoản thật đang hoạt động trước khi bật xác thực OTP
UPDATE users
SET email_verified = TRUE,
    email_verified_at = CURRENT_TIMESTAMP(6)
WHERE status = 'ACTIVE';

CREATE TABLE email_otp_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    email VARCHAR(255) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_email_otp_tokens PRIMARY KEY (id),
    CONSTRAINT fk_email_otp_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_email_otp_lookup (email, purpose, created_at),
    INDEX idx_email_otp_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
