package com.cohortprep.trolyonthi.admin.dto;

public record AdminOverviewResponse(
        long totalStudentAccounts,
        long activeStudentAccounts,
        long totalAdminAccounts,
        long totalCourses,
        long totalChapters,
        long totalCohorts
) {
}
