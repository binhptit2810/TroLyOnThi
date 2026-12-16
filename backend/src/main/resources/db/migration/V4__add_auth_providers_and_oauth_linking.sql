-- Cho phép tài khoản đăng nhập chỉ bằng OAuth (Google) không cần lưu mật khẩu giả
ALTER TABLE users
    MODIFY COLUMN password_hash VARCHAR(255) NULL;

ALTER TABLE users
    ADD COLUMN avatar_url VARCHAR(500) NULL;

-- Tách danh tính đăng nhập theo phương thức xác thực (1 user có thể liên kết nhiều provider)
CREATE TABLE auth_providers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    provider VARCHAR(32) NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    provider_email VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_auth_providers PRIMARY KEY (id),
    CONSTRAINT fk_auth_providers_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_auth_providers_user_provider UNIQUE (user_id, provider),
    CONSTRAINT uq_auth_providers_provider_uid UNIQUE (provider, provider_user_id),
    INDEX idx_auth_providers_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Backfill phương thức LOCAL cho người dùng cũ đã có mật khẩu (không tự động liên kết Google)
INSERT INTO auth_providers (user_id, provider, provider_user_id, provider_email, created_at, updated_at)
SELECT id, 'LOCAL', CONCAT('local:', id), email, created_at, updated_at
FROM users
WHERE password_hash IS NOT NULL;

-- Lưu trữ state, nonce và PKCE code_verifier dùng 1 lần cho luồng OAuth 2.0 Authorization Code
CREATE TABLE oauth_authorization_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    state_hash VARCHAR(64) NOT NULL,
    provider VARCHAR(32) NOT NULL,
    mode VARCHAR(16) NOT NULL,
    nonce VARCHAR(128) NOT NULL,
    code_verifier VARCHAR(128) NOT NULL,
    initiating_user_id BIGINT NULL,
    return_path VARCHAR(255) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_oauth_auth_requests PRIMARY KEY (id),
    CONSTRAINT uq_oauth_auth_requests_state UNIQUE (state_hash),
    CONSTRAINT fk_oauth_auth_requests_user FOREIGN KEY (initiating_user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_oauth_auth_requests_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Yêu cầu xác minh quyền sở hữu tài khoản trước khi liên kết Google (ngăn Account Takeover / Pre-hijacking)
CREATE TABLE account_link_challenges (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL,
    target_user_id BIGINT NOT NULL,
    provider VARCHAR(32) NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    provider_email VARCHAR(255) NOT NULL,
    provider_email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    provider_name VARCHAR(120) NULL,
    provider_avatar_url VARCHAR(500) NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_account_link_challenges PRIMARY KEY (id),
    CONSTRAINT uq_account_link_challenges_token UNIQUE (token_hash),
    CONSTRAINT fk_account_link_challenges_user FOREIGN KEY (target_user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_account_link_challenges_user (target_user_id),
    INDEX idx_account_link_challenges_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
