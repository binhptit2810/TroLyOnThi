package com.cohortprep.trolyonthi.admin.dto;

import com.cohortprep.trolyonthi.quizzes.ModerationDto;

public record AdminOverviewResponse(
        long totalStudentAccounts,
        long activeStudentAccounts,
        long totalAdminAccounts,
        long totalCourses,
        long totalChapters,
        long totalCohorts,
        ModerationDto.Stats moderation
) {
}
