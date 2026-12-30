package com.cohortprep.trolyonthi.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StudyStreakServiceTest {
    private final LocalDate today = LocalDate.of(2026, 12, 29);

    @Test
    void vietnamMidnightStartsANewDay() {
        var repo = mock(StudyDayRepository.class);
        var service = new StudyStreakService(repo);
        service.record(1L, Instant.parse("2026-12-28T16:59:59Z"));
        service.record(1L, Instant.parse("2026-12-28T17:00:00Z"));
        verify(repo).record(1L, today.minusDays(1));
        verify(repo).record(1L, today);
    }

    @Test
    void calendarShowsAtMostSevenDaysWithoutTruncatingTheStreakAtNewYear() {
        var januaryFirst = LocalDate.of(2027, 1, 1);
        var days = januaryFirst.minusDays(9).datesUntil(januaryFirst.plusDays(1)).toList();
        var result = StudyStreakService.calculate(days, januaryFirst);
        assertThat(result.current()).isEqualTo(10);
        assertThat(result.best()).isEqualTo(10);
        assertThat(result.studiedToday()).isTrue();
        assertThat(result.lastSevenDays()).containsExactlyElementsOf(days.subList(3, 10));

        var tomorrow = StudyStreakService.calculate(days, januaryFirst.plusDays(1));
        assertThat(tomorrow.current()).isEqualTo(10);
        assertThat(tomorrow.studiedToday()).isFalse();
        assertThat(tomorrow.lastSevenDays()).containsExactlyElementsOf(days.subList(4, 10));
    }

    @Test
    void gapBreaksTheStreakButRetainsBestAndFiltersWeek() {
        var days = List.of(today.minusDays(8), today.minusDays(7), today.minusDays(6), today.minusDays(1), today);
        var result = StudyStreakService.calculate(days, today);
        assertThat(result.best()).isEqualTo(3);
        assertThat(result.current()).isEqualTo(2);
        assertThat(result.lastSevenDays()).containsExactlyElementsOf(days.subList(2, 5));
        assertThat(StudyStreakService.calculate(days, today.plusDays(1)).current()).isEqualTo(2);
        assertThat(StudyStreakService.calculate(days, today.plusDays(2)).current()).isZero();
        assertThat(StudyStreakService.calculate(List.of(), today).best()).isZero();
    }
}
