package com.cohortprep.trolyonthi.progress;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class StudyStreakService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final StudyDayRepository repository;

    StudyStreakService(StudyDayRepository repository) {
        this.repository = repository;
    }

    public void record(Long owner, Instant time) {
        repository.record(owner, time.atZone(ZONE).toLocalDate());
    }

    public record Streak(int current, int best, boolean studiedToday, LocalDate today, List<LocalDate> lastSevenDays) {}

    Streak get(Long owner) {
        var today = LocalDate.now(ZONE);
        return calculate(repository.days(owner, today), today);
    }

    static Streak calculate(List<LocalDate> days, LocalDate today) {
        LocalDate previous = null;
        int current = 0;
        int best = 0;
        for (var day : days) {
            current = day.minusDays(1).equals(previous) ? current + 1 : 1;
            best = Math.max(best, current);
            previous = day;
        }
        // Today's unfinished day does not break yesterday's streak.
        if (previous == null || previous.isBefore(today.minusDays(1))) current = 0;
        return new Streak(current, best, today.equals(previous), today,
                days.stream().filter(day -> day.isAfter(today.minusDays(7))).toList());
    }
}
