CREATE TABLE admin_passkeys (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    credential_id VARBINARY(1023) NOT NULL UNIQUE,
    user_handle VARBINARY(64) NOT NULL,
    public_key_cose BLOB NOT NULL,
    signature_count BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_used_at DATETIME(6),
    INDEX ix_passkeys_user(user_id),
    FOREIGN KEY (user_id) REFERENCES admin_totp(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
