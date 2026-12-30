package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;

class AiQuotaTest {
    @Test void vietnamMidnightAndConfigurablePerUserLimit() {
        assertThat(AiQuota.day(Instant.parse("2026-12-30T16:59:59Z"))).hasDayOfMonth(30);
        assertThat(AiQuota.day(Instant.parse("2026-12-30T17:00:00Z"))).hasDayOfMonth(31);
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:daily;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        db.execute("create table ai_daily_usage(user_id bigint, usage_day date, calls_used int, primary key(user_id,usage_day))");
        var quota = new AiQuota(db, 2);
        quota.reserve(1);
        assertThat(quota.balance(1).remaining()).isOne();
        quota.reserve(1);
        assertThatThrownBy(() -> quota.reserve(1)).isInstanceOf(TooManyRequestsException.class);
        assertThat(quota.balance(2).remaining()).isEqualTo(2);
        assertThat(new AiQuota(db, 2).balance(1).remaining()).isZero();
    }
}
