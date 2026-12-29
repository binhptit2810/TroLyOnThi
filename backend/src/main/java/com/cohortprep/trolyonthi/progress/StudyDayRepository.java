package com.cohortprep.trolyonthi.progress;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class StudyDayRepository {
    private final JdbcTemplate jdbc;

    StudyDayRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void record(Long owner, LocalDate day) {
        // Atomic even when another tab submits a quiz during a lecture save.
        jdbc.update("INSERT INTO study_days (owner_id, study_date) VALUES (?, ?) ON DUPLICATE KEY UPDATE study_date = ?",
                owner, day, day);
    }

    List<LocalDate> days(Long owner, LocalDate today) {
        return jdbc.queryForList("SELECT study_date FROM study_days WHERE owner_id = ? AND study_date <= ? ORDER BY study_date",
                LocalDate.class, owner, today);
    }
}
