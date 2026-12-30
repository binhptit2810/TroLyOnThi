CREATE TABLE admin_totp (
    user_id BIGINT PRIMARY KEY,
    encrypted_seed VARCHAR(512) NOT NULL,
    last_step BIGINT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE admin_recovery_codes (
    user_id BIGINT NOT NULL,
    code_hash CHAR(64) NOT NULL,
    PRIMARY KEY(user_id, code_hash),
    FOREIGN KEY (user_id) REFERENCES admin_totp(user_id) ON DELETE CASCADE
);

CREATE TABLE admin_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NOT NULL,
    action_name VARCHAR(48) NOT NULL,
    target_id BIGINT NOT NULL,
    occurred_at DATETIME(6) NOT NULL
);
