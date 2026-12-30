CREATE TABLE ai_daily_usage (
    user_id BIGINT NOT NULL,
    usage_day DATE NOT NULL,
    calls_used INT NOT NULL,
    PRIMARY KEY (user_id, usage_day),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
