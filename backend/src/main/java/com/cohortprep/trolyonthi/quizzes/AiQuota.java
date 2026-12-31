package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiQuota {
    public record Balance(int limit, int remaining, LocalDate day) {}
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final JdbcTemplate db;
    private final int limit;

    public AiQuota(JdbcTemplate db, @Value("${APP_AI_DAILY_LIMIT:50}") int limit) {
        if (limit < 0) throw new IllegalArgumentException("APP_AI_DAILY_LIMIT must be nonnegative");
        this.db = db;
        this.limit = limit;
    }

    static LocalDate day(Instant instant) {
        return instant.atZone(VIETNAM).toLocalDate();
    }

    public Balance balance(long user) {
        var today = day(Instant.now());
        int used = db.queryForObject("""
                SELECT COALESCE(MAX(calls_used),0) FROM ai_daily_usage WHERE user_id=? AND usage_day=?
                """, Integer.class, user, today);
        return new Balance(limit, Math.max(0, limit - used), today);
    }

    @Transactional
    public void reserve(long user, String model, String once) {
        com.cohortprep.trolyonthi.account.AiConsent.require(db, user, model, once);
        reserve(user);
    }

    // One committed reservation per provider request, including timeouts. No lock during network I/O.
    @Transactional
    public void reserve(long user) {
        var today = day(Instant.now());
        db.update("""
                INSERT INTO ai_daily_usage(user_id, usage_day, calls_used) VALUES(?,?,0)
                ON DUPLICATE KEY UPDATE calls_used=calls_used
                """, user, today);
        if (db.update("""
                UPDATE ai_daily_usage SET calls_used=calls_used+1
                WHERE user_id=? AND usage_day=? AND calls_used<?
                """, user, today, limit) != 1) {
            throw new TooManyRequestsException("AI_DAILY_LIMIT", "Bạn đã hết lượt AI. Hạn mức làm mới lúc 0 giờ Việt Nam.");
        }
    }
}
