package com.cohortprep.trolyonthi.cohorts.dto;

import com.cohortprep.trolyonthi.cohorts.Cohort;
import com.cohortprep.trolyonthi.cohorts.CohortMember;
import com.cohortprep.trolyonthi.cohorts.CohortMemberRole;
import java.time.Instant;

public record CohortSummaryResponse(
        Long id,
        String name,
        String subjectName,
        String joinCode,
        String ownerDisplayName,
        CohortMemberRole memberRole,
        long memberCount,
        Instant joinedAt,
        Instant createdAt
) {
    public static CohortSummaryResponse from(CohortMember membership, long memberCount) {
        Cohort cohort = membership.getCohort();
        return new CohortSummaryResponse(
                cohort.getId(),
                cohort.getName(),
                cohort.getSubjectName(),
                cohort.getJoinCode(),
                cohort.getOwner().getDisplayName(),
                membership.getMemberRole(),
                memberCount,
                membership.getJoinedAt(),
                cohort.getCreatedAt()
        );
    }
}
